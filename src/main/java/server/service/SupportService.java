package server.service;

import global.protocol.ErrorCode;
import global.protocol.dto.CancelSupportRequest;
import global.protocol.dto.CancelSupportResponse;
import global.protocol.type.FundingState;
import global.protocol.dto.MySupportListRequest;
import global.protocol.dto.MySupportListResponse;
import global.protocol.dto.item.SupportItem;
import global.protocol.type.SupportListFilter;
import global.protocol.dto.SupportRewardRequest;
import global.protocol.dto.SupportRewardResponse;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import server.error.FundingException;
import server.persistence.dao.FundingSupportDAO;
import server.persistence.dto.FundingSupportDTO;
import server.persistence.dto.MySupportDTO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;
import server.util.ServerLog;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;


public class SupportService {

    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SqlSessionFactory sqlSessionFactory;
    private final FundingSupportDAO supportDAO;

    public SupportService(SqlSessionFactory sqlSessionFactory, FundingSupportDAO supportDAO) {
        this.sqlSessionFactory = sqlSessionFactory;
        this.supportDAO = supportDAO;
    }

    // 리워드 신청 + 동시성 제어
    public SupportRewardResponse apply(UserDTO loginUser, SupportRewardRequest req) {
        // 1) 권한
        RoleGuard.requireSupporter(loginUser);

        // 2) 입력값
        if (req == null || req.getProjectId() <= 0 || req.getRewardId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "프로젝트/리워드 ID 누락");
        }
        if (req.getRewardCount() < 1) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "신청 개수=" + req.getRewardCount());
        }

        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                ServerLog.step("트랜잭션 시작 (autoCommit=false)");

                // 3) 프로젝트
                ProjectDTO project = supportDAO.findProjectStatus(session, req.getProjectId());
                checkProjectAppliable(project, req.getProjectId());
                ServerLog.step("프로젝트 확인: [" + project.getProjectId() + "] " + project.getTitle()
                        + " (" + project.getApprovalStatus() + ", " + project.getProgressStatus() + ")");

                // 4) 리워드 행 잠금 (동시성 제어)
                ServerLog.step("리워드 행 잠금 요청: SELECT ... FOR UPDATE (rewardId=" + req.getRewardId() + ")");
                RewardDTO reward = supportDAO.lockReward(session, req.getRewardId());
                if (reward == null) {
                    throw new FundingException(ErrorCode.REWARD_NOT_FOUND, "rewardId=" + req.getRewardId());
                }
                ServerLog.step("리워드 행 잠금 획득: [" + reward.getRewardId() + "] " + reward.getTitle());

                // 5) 리워드 소속
                if (!reward.getProjectId().equals(req.getProjectId())) {
                    throw new FundingException(ErrorCode.REWARD_NOT_IN_PROJECT,
                            "rewardId=" + reward.getRewardId() + " 은 projectId=" + reward.getProjectId() + " 소속");
                }

                // 6) 프로젝트당 리워드 1개
                if (supportDAO.hasActiveSupportInProject(session, loginUser.getUserId(), req.getProjectId())) {
                    throw new FundingException(ErrorCode.ALREADY_SUPPORTED, "projectId=" + req.getProjectId());
                }

                // 7) 배송정보
                FundingSupportDTO support = buildSupport(session, loginUser, req);

                // 8) 잔여 수량
                //    (FOR SHARE 잠금 읽기: 잠금을 기다리는 동안 다른 트랜잭션이 commit 한 신청까지 반영된 최신 값)
                int remain = supportDAO.getRemainStockLocked(session, reward);
                ServerLog.step("잔여 수량 확인: 잔여=" + remain + ", 신청=" + req.getRewardCount());
                if (remain < req.getRewardCount()) {
                    throw new FundingException(ErrorCode.OUT_OF_STOCK,
                            "잔여=" + remain + ", 신청=" + req.getRewardCount());
                }

                // 9) INSERT
                Long supportId = supportDAO.insertSupport(session, support);
                if (supportId == null) {
                    throw new IllegalStateException("후원 INSERT 실패");
                }
                ServerLog.step("후원 INSERT 완료: @SelectKey supportId=" + supportId);

                // 10) 소진 상태
                int remainAfter = remain - req.getRewardCount();
                Long updatedRewardId = supportDAO.updateSoldOutStatus(session, reward.getRewardId(), remainAfter == 0);
                ServerLog.step("소진 상태 갱신: @SelectKey rewardId=" + updatedRewardId
                        + ", sold_out=" + (remainAfter == 0) + ", 남은 수량=" + remainAfter);

                // 11) commit
                session.commit();
                ServerLog.step("commit → 리워드 행 잠금 해제");

                return SupportRewardResponse.builder()
                        .supportId(supportId)
                        .projectId(project.getProjectId())
                        .projectName(project.getTitle())
                        .rewardId(reward.getRewardId())
                        .rewardName(reward.getTitle())
                        .rewardCount(support.getRewardCount())
                        .amount(reward.getPrice() * support.getRewardCount())
                        .remainQty(remainAfter)
                        .supportedAt(support.getProcessedAt().format(DATE_TIME))
                        .build();

            } catch (RuntimeException e) {
                session.rollback(true);
                ServerLog.step("rollback → 리워드 행 잠금 해제");
                throw e;
            }
        }
    }

    // 신청 가능한 프로젝트인지 검사: 존재 → 승인 → 진행 중
    private void checkProjectAppliable(ProjectDTO project, long projectId) {
        if (project == null) {
            throw new FundingException(ErrorCode.PROJECT_NOT_FOUND, "projectId=" + projectId);
        }
        if (!"approved".equals(project.getApprovalStatus())) {
            throw new FundingException(ErrorCode.PROJECT_NOT_APPROVED, "심사 상태=" + project.getApprovalStatus());
        }
        if (!"ongoing".equals(project.getProgressStatus())) {
            throw new FundingException(ErrorCode.PROJECT_NOT_ONGOING, "진행 상태=" + project.getProgressStatus());
        }
    }

    // 요청의 배송정보로 INSERT 할 후원 DTO 를 만든다. 빈 칸은 회원 정보로 채운다.
    private FundingSupportDTO buildSupport(SqlSession session, UserDTO loginUser, SupportRewardRequest req) {
        UserDTO user = supportDAO.findUserForDelivery(session, loginUser.getUserId());
        if (user == null) {
            throw new FundingException(ErrorCode.USER_NOT_FOUND, "userId=" + loginUser.getUserId());
        }

        String name = firstNonBlank(req.getRecipientName(), user.getName());
        String contact = firstNonBlank(req.getRecipientContact(), user.getContact());
        String address = firstNonBlank(req.getDeliveryAddress(), user.getAddress());
        // 상세주소는 주소를 직접 입력한 경우 그대로 쓰고(빈 값 허용), 주소를 회원 정보로 채운 경우 회원 상세주소를 쓴다
        String detail = isBlank(req.getDeliveryAddress())
                ? user.getDetailAddress()
                : req.getDeliveryDetailAddress();

        if (name == null || contact == null || address == null) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "유효하지 않은 배송정보 (수령인/연락처/주소 누락)");
        }
        ServerLog.step("배송정보 확정: " + name + " / " + contact + " / " + address + " " + (detail == null ? "" : detail));

        return FundingSupportDTO.builder()
                .userId(loginUser.getUserId())
                .rewardId(req.getRewardId())
                .rewardCount(req.getRewardCount())
                .processedAt(LocalDateTime.now().withNano(0))
                .recipientName(name)
                .recipientContact(contact)
                .deliveryAddress(address)
                .deliveryDetailAddress(detail)
                .cancelStatus(false)
                .build();
    }

    // 리워드 취소

    public CancelSupportResponse cancel(UserDTO loginUser, CancelSupportRequest req) {
        // 1) 권한
        RoleGuard.requireSupporter(loginUser);
        if (req == null || req.getSupportId() <= 0) {
            throw new FundingException(ErrorCode.INVALID_INPUT, "후원 ID 누락");
        }

        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                ServerLog.step("트랜잭션 시작 (autoCommit=false)");

                // 2) 어느 리워드의 후원인지 (잠금 없이 먼저 확인)
                FundingSupportDTO found = supportDAO.findSupportById(session, req.getSupportId());
                if (found == null || !found.getUserId().equals(loginUser.getUserId())) {
                    // 남의 후원 ID 는 "없는 후원"으로 응답해 존재 여부를 알려주지 않는다
                    throw new FundingException(ErrorCode.SUPPORT_NOT_FOUND, "supportId=" + req.getSupportId()
                            + (found == null ? " 없음" : " 본인 후원 아님"));
                }

                // 3) 리워드 행 잠금
                ServerLog.step("리워드 행 잠금 요청: SELECT ... FOR UPDATE (rewardId=" + found.getRewardId() + ")");
                RewardDTO reward = supportDAO.lockReward(session, found.getRewardId());
                ServerLog.step("리워드 행 잠금 획득: [" + reward.getRewardId() + "] " + reward.getTitle());

                // 4) 후원 행 잠금 후 다시 확인 (그 사이 다른 요청이 취소했을 수 있음)
                FundingSupportDTO support = supportDAO.lockSupport(session, req.getSupportId());
                if (support.isCancelStatus()) {
                    throw new FundingException(ErrorCode.SUPPORT_NOT_FOUND, "supportId=" + req.getSupportId() + " 이미 취소됨");
                }
                ServerLog.step("후원 행 잠금 획득: supportId=" + support.getSupportId()
                        + ", 개수=" + support.getRewardCount());

                // 5) 프로젝트: 진행 중일 때만 취소 가능
                ProjectDTO project = supportDAO.findProjectStatus(session, reward.getProjectId());
                ServerLog.step("프로젝트 확인: [" + project.getProjectId() + "] " + project.getTitle()
                        + " (" + project.getProgressStatus() + ")");
                if (!"ongoing".equals(project.getProgressStatus())) {
                    throw new FundingException(ErrorCode.PROJECT_NOT_ONGOING,
                            "마감된 프로젝트 취소 요청, 진행 상태=" + project.getProgressStatus());
                }

                // 6) 취소 UPDATE
                Long canceledId = supportDAO.cancelSupport(session, support.getSupportId(), loginUser.getUserId());
                if (canceledId == null) {
                    throw new FundingException(ErrorCode.SUPPORT_NOT_FOUND, "취소된 행 없음");
                }
                ServerLog.step("후원 취소 UPDATE 완료: @SelectKey supportId=" + canceledId);

                // 7) 소진 상태 다시 계산 (FOR SHARE 로 최신 값)
                int remainAfter = supportDAO.getRemainStockLocked(session, reward);
                Long updatedRewardId = supportDAO.updateSoldOutStatus(session, reward.getRewardId(), remainAfter <= 0);
                ServerLog.step("소진 상태 갱신: @SelectKey rewardId=" + updatedRewardId
                        + ", sold_out=" + (remainAfter <= 0) + ", 남은 수량=" + remainAfter);

                // 8) commit
                session.commit();
                ServerLog.step("commit → 잠금 해제");

                return CancelSupportResponse.builder()
                        .supportId(canceledId)
                        .projectId(project.getProjectId())
                        .projectName(project.getTitle())
                        .rewardId(reward.getRewardId())
                        .rewardName(reward.getTitle())
                        .rewardCount(support.getRewardCount())
                        .refundAmount(reward.getPrice() * support.getRewardCount())
                        .remainQty(remainAfter)
                        .canceledAt(LocalDateTime.now().format(DATE_TIME))
                        .build();

            } catch (RuntimeException e) {
                session.rollback(true);
                ServerLog.step("rollback → 잠금 해제");
                throw e;
            }
        }
    }

    // 후원 내역 조회 (서포터 마이페이지)

    public MySupportListResponse findMySupports(UserDTO loginUser, MySupportListRequest req) {
        RoleGuard.requireSupporter(loginUser);

        SupportListFilter filter = (req == null || req.getFilter() == null) ? SupportListFilter.ALL : req.getFilter();
        Boolean closed = switch (filter) {
            case ALL -> null;
            case ONGOING -> false;
            case CLOSED -> true;
        };
        ServerLog.step("필터=" + filter + " → 동적 쿼리 조건 closed=" + closed);

        List<MySupportDTO> rows;
        try (SqlSession session = sqlSessionFactory.openSession()) {
            rows = supportDAO.findMySupports(session, loginUser.getUserId(), closed);
        }
        ServerLog.step("후원 내역 조회 완료: " + rows.size() + "건");

        List<SupportItem> items = rows.stream().map(SupportService::toSupportItem).toList();
        long total = items.stream().mapToLong(SupportItem::getAmount).sum();
        return new MySupportListResponse(filter, new java.util.ArrayList<>(items), total);
    }

    // 응답용 SupportItem (화면에 필요한 값 계산)
    private static SupportItem toSupportItem(MySupportDTO row) {
        FundingState state = toFundingState(row.getProgressStatus());
        boolean reviewed = row.getReviewId() != null;
        int count = row.getRewardCount() == null ? 0 : row.getRewardCount();
        long price = row.getPrice() == null ? 0 : row.getPrice();

        return SupportItem.builder()
                .supportId(row.getSupportId())
                .projectId(row.getProjectId())
                .projectName(row.getProjectTitle())
                .rewardId(row.getRewardId())
                .rewardName(row.getRewardTitle())
                .rewardCount(count)
                .amount(price * count)
                .supportedAt(row.getProcessedAt() == null ? "" : row.getProcessedAt().format(DATE_TIME))
                .fundingState(state.name())
                .reviewed(reviewed)
                .reviewable(state == FundingState.SUCCESS && !reviewed)
                .cancelable(state == FundingState.ONGOING)
                .build();
    }

    static FundingState toFundingState(String progressStatus) {
        if ("success".equals(progressStatus)) return FundingState.SUCCESS;
        if ("fail".equals(progressStatus)) return FundingState.FAILED;
        return FundingState.ONGOING;   // ready, ongoing
    }

    private static String firstNonBlank(String first, String second) {
        if (!isBlank(first)) return first.trim();
        if (!isBlank(second)) return second.trim();
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
