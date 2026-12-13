package client.view;

import global.protocol.type.DetailAction;
import global.protocol.dto.GetProjectImageRequest;
import global.protocol.dto.GetRewardImageRequest;
import global.protocol.dto.ProjectImageResponse;
import global.protocol.dto.RewardImageResponse;
import global.protocol.dto.ProjectDetailRequest;
import global.protocol.dto.ProjectDetailResponse;
import global.protocol.dto.item.RewardItem;

import java.text.DecimalFormat;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * [클라이언트] 프로젝트 상세보기 화면
 *
 * 이벤트 흐름: 프로젝트 목록 → 프로젝트 선택 → 상세보기 → 다음 메뉴 선택
 * 다음 메뉴는 서버가 보낸 availableActions 로 만든다. (유저 유형별로 다름)
 *  - 서포터           : 리워드 신청(진행 중일 때) / 좋아요 / 돌아가기
 *  - 프로젝트 메이커  : 리뷰 보기(마감일 때) / 돌아가기
 *  - 공통            : 리워드 사진 보기(목록이 있을 때) / 프로젝트 대표 사진 보기 / 돌아가기
 */
public class ProjectDetailClientView {

    private static final DecimalFormat MONEY = new DecimalFormat("#,##0");

    private final ConsoleInput in;
    private final BiConsumer<String, byte[]> preview;

    public ProjectDetailClientView(ConsoleInput in) {
        this(in, PhotoViewer::show);
    }

    ProjectDetailClientView(ConsoleInput in, BiConsumer<String, byte[]> preview) {
        this.in = in;
        this.preview = preview;
    }

    // 목록 화면에서 고른 프로젝트로 상세보기 요청을 만든다
    public ProjectDetailRequest makeProjectDetail(long projectId) {
        return new ProjectDetailRequest(projectId);
    }

    // 상세 정보 + 리워드 표 출력
    public void printProjectDetail(ProjectDetailResponse res) {
        System.out.println("\n========== 프로젝트 상세 ==========");
        System.out.println("[" + res.getProjectId() + "] " + res.getTitle());
        if (!res.getSubtitle().isBlank()) {
            System.out.println("    " + res.getSubtitle());
        }
        System.out.println();

        TablePrinter info = new TablePrinter("항목", "내용");
        info.addRow("메이커", res.getMakerNickname());
        info.addRow("카테고리", category(res.getCategory()));
        info.addRow("진행 상태", progress(res.getProgressStatus()));
        if (res.isShowApprovalStatus()) {                       // 준비 중 + 프로젝트 메이커만
            info.addRow("심사 상태", approval(res.getApprovalStatus()));
        }
        info.addRow("목표 금액", MONEY.format(res.getGoalAmount()) + "원");
        info.addRow("모인 금액", MONEY.format(res.getCurrentAmount()) + "원 (" + res.getAchievementRate() + "%)");
        info.addRow("후원자 수", res.getSupporterCount() + "명");
        info.addRow("좋아요 수", res.getLikeCount() + "개");
        if (res.isShowLike()) {                                 // 서포터만
            info.addRow("내 좋아요", LikeClientView.likeMark(res.isLiked()));
        }
        info.addRow("펀딩 기간", range(res.getFundingStartAt(), res.getFundingEndAt()));
        info.addRow("결제 예정일", dash(res.getPaymentDueAt()));
        info.addRow("배송 시작일", dash(res.getDeliveryStartAt()));
        info.print();

        System.out.println("\n[프로젝트 소개]");
        System.out.println(res.getIntroduction().isBlank() ? "-" : res.getIntroduction());
        if (!res.getItemInfo().isBlank()) {
            System.out.println("\n[선물 소개]");
            System.out.println(res.getItemInfo());
        }

        printRewards(res);
    }

    // 리워드 표 (상세보기, 리워드 신청 전 선택 화면에서 같이 사용)
    public void printRewards(ProjectDetailResponse res) {
        System.out.println("\n[리워드]");
        TablePrinter rewards = new TablePrinter("ID", "리워드", "내용", "가격", "신청/총수량", "남은 수량", "상태")
                .alignRight(0, 3, 4, 5);
        for (RewardItem r : res.getRewards()) {
            rewards.addRow(r.getRewardId(), r.getRewardName(), r.getContent(),
                    MONEY.format(r.getPrice()) + "원",
                    r.getAppliedCount() + "/" + r.getTotalCount(),
                    r.getRemainCount(),
                    isSoldOut(r) ? "소진" : "신청 가능");
        }
        rewards.print();
    }

    // 화면의 번호는 이 목록에서만 유효하다. 서버에는 선택한 행의 실제 rewardId를 보낸다.
    public void browseRewardImages(ProjectDetailResponse detail,
                                   Function<GetRewardImageRequest, RewardImageResponse> request) {
        List<RewardItem> items = detail.getRewards();
        if (items.isEmpty()) {
            System.out.println("등록된 리워드가 없습니다.");
            return;
        }
        TablePrinter choices = new TablePrinter("번호", "리워드", "내용", "가격").alignRight(0, 3);
        for (int i = 0; i < items.size(); i++) {
            RewardItem item = items.get(i);
            choices.addRow(i + 1, item.getRewardName(), item.getContent(), MONEY.format(item.getPrice()) + "원");
        }
        while (true) {
            System.out.println("\n[리워드 사진 보기]");
            choices.print();
            int number = in.number("사진을 볼 번호 (0: 상세보기로 돌아가기): ", 0, items.size());
            if (number == 0) return;

            RewardItem item = items.get(number - 1);
            RewardImageResponse photo = request.apply(new GetRewardImageRequest(
                    detail.getProjectId(), item.getRewardId()));
            // 실패 메시지는 다른 상세 메뉴와 똑같이 호출부에서 출력한다.
            if (photo != null) preview.accept("리워드 사진 · " + item.getRewardName(), photo.imgBlob());
        }
    }

    public void showProjectImage(ProjectDetailResponse detail,
                                 Function<GetProjectImageRequest, ProjectImageResponse> request) {
        List<Long> imageIds = detail.getProjectImageIds();
        if (imageIds.isEmpty()) {
            ProjectImageResponse photo = request.apply(new GetProjectImageRequest(detail.getProjectId()));
            if (photo != null) preview.accept("프로젝트 대표 사진 · " + detail.getTitle(), photo.imgBlob());
            return;
        }

        TablePrinter choices = new TablePrinter("번호", "사진 ID").alignRight(0, 1);
        for (int i = 0; i < imageIds.size(); i++) {
            choices.addRow(i + 1, imageIds.get(i));
        }
        choices.print();

        while (true) {
            int number = in.number("사진을 볼 번호 (0: 상세보기로 돌아가기): ", 0, imageIds.size());
            if (number == 0) {
                return;
            }
            Long imageId = imageIds.get(number - 1);
            ProjectImageResponse photo = request.apply(new GetProjectImageRequest(detail.getProjectId(), imageId));
            if (photo != null) {
                preview.accept(detail.getTitle() + " · 사진 " + imageId, photo.imgBlob());
            }
        }
    }

    static boolean isSoldOut(RewardItem r) {
        return r.isSoldOut() || r.getRemainCount() == 0;
    }

    //다음 메뉴 선택. 서버가 보낸 availableActions 순서대로 번호를 매기고 0은 돌아가기.
    public DetailAction selectAction(ProjectDetailResponse res) {
        List<DetailAction> actions = res.getAvailableActions();
        System.out.println("\n---------- 메뉴 ----------");
        for (int i = 0; i < actions.size(); i++) {
            DetailAction action = actions.get(i);
            String label = action == DetailAction.GET_PROJECT_IMAGE ? "프로젝트 사진 보기" : action.getLabel();
            System.out.println((i + 1) + ". " + label);
        }
        System.out.println("0. 돌아가기");
        int n = in.number("선택: ", 0, actions.size());
        return n == 0 ? null : actions.get(n - 1);
    }


    static String progress(String s) {
        switch (s) {
            case "ready":   return "준비 중";
            case "ongoing": return "진행 중";
            case "success": return "마감(성공)";
            case "fail":    return "마감(실패)";
            default:        return s;
        }
    }

    static String approval(String s) {
        switch (s) {
            case "awaiting":   return "심사 대기";
            case "approved":   return "승인";
            case "unapproved": return "반려";
            default:           return s;
        }
    }

    static String category(String s) {
        switch (s) {
            case "tech":    return "테크·가전";
            case "fashion": return "패션·잡화";
            case "beauty":  return "뷰티";
            case "food":    return "푸드";
            case "living":  return "홈·리빙";
            case "hobby":   return "취미·문구";
            case "pet":     return "반려동물";
            case "culture": return "문화·레저";
            default:        return s;
        }
    }

    private static String range(String from, String to) {
        return dash(from) + " ~ " + dash(to);
    }

    private static String dash(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }
}
