package client.view;

import global.protocol.dto.CancelSupportRequest;
import global.protocol.dto.CancelSupportResponse;
import global.protocol.dto.ProjectDetailResponse;
import global.protocol.dto.SupportRewardRequest;
import global.protocol.dto.SupportRewardResponse;
import global.protocol.type.DetailAction;

import java.text.DecimalFormat;

/**
 * [클라이언트] 리워드 신청 / 취소 화면 (서포터)
 *
 * 이벤트 흐름: 프로젝트 조회 → 프로젝트 상세보기(리워드 표) → 리워드 신청
 *            (프로젝트 ID 로 바로 신청할 때: 프로젝트 ID 입력 → 상세보기 요청으로 검증(checkSupportable) → 리워드 표 → 리워드 입력)
 *  - inputSupportReward(): 상세보기에서 보던 프로젝트 ID 를 받아, 리워드/수량/배송정보를 입력받아 요청 DTO 를 만든다.
 *  - printSupportReward(): 서버의 성공 응답을 출력한다. (실패는 ResultView.error)
 *
 */
public class SupportClientView {

    static final DecimalFormat MONEY = new DecimalFormat("#,###");

    private final ConsoleInput in;

    public SupportClientView(ConsoleInput in) {
        this.in = in;
    }

    /**
     * 리워드를 입력받기 전에, 상세보기 응답으로 이 프로젝트에 신청할 수 있는지 확인한다.
     * 신청할 수 없으면 이유를 출력하고 false.
     *  - 없는 프로젝트 / 승인되지 않은 프로젝트는 상세보기 요청 자체가 실패하므로 여기까지 오지 않는다.
     *  - 신청 가능 여부는 서버가 보낸 availableActions(SUPPORT_REWARD)로 판단한다.
     *    (최종 검증은 신청 요청 때 서버가 다시 한다. 그 사이 마감되거나 수량이 소진될 수 있으므로)
     */
    public boolean checkSupportable(ProjectDetailResponse detail) {
        String title = "[" + detail.getProjectId() + "] " + detail.getTitle();
        if (!detail.getAvailableActions().contains(DetailAction.SUPPORT_REWARD)) {
            String reason = switch (detail.getProgressStatus()) {
                case "ready" -> "아직 펀딩이 시작되지 않은(준비 중) 프로젝트입니다.";
                case "success", "fail" -> "펀딩이 마감된 프로젝트입니다.";
                default -> "서포터만 리워드를 신청할 수 있습니다.";   // 진행 중인데 동작이 없으면 서포터가 아님
            };
            System.out.println("[신청 불가] " + title + " - " + reason);
            return false;
        }
        if (detail.getRewards().stream().allMatch(ProjectDetailClientView::isSoldOut)) {
            System.out.println("[신청 불가] " + title + " - 신청 가능한 리워드가 없습니다. (모두 소진)");
            return false;
        }
        return true;
    }

    // 리워드 신청 입력. 리워드 번호에 0을 입력하면 신청을 그만두고 null 을 돌려준다.
    public SupportRewardRequest inputSupportReward(long projectId) {
        System.out.println("\n========== 리워드 신청 ==========");
        int rewardId = in.number("신청할 리워드 ID (0: 취소): ");
        if (rewardId <= 0) {
            System.out.println("리워드 신청을 취소했습니다.");
            return null;
        }
        int count = in.number("신청 개수 (1 이상): ", 1, Integer.MAX_VALUE);

        SupportRewardRequest req = SupportRewardRequest.builder()
                .projectId(projectId)
                .rewardId(rewardId)
                .rewardCount(count)
                .build();

        // 배송정보: 입력하지 않으면 서버가 회원 정보(이름/연락처/주소)로 채운다
        if (in.yes("배송정보를 직접 입력하시겠습니까? (n: 회원 정보 사용)")) {
            req.setRecipientName(in.line("수령인 이름: "));
            req.setRecipientContact(in.line("수령인 연락처: "));
            req.setDeliveryAddress(in.line("배송 주소: "));
            req.setDeliveryDetailAddress(in.line("배송 상세주소: "));
        }
        return req;
    }

    // 리워드 신청 성공 결과 출력
    public void printSupportReward(SupportRewardResponse res) {
        System.out.println("\n========== 리워드 신청 결과 ==========");
        new TablePrinter("항목", "내용")
                .addRow("후원 ID", res.getSupportId())
                .addRow("프로젝트", "[" + res.getProjectId() + "] " + res.getProjectName())
                .addRow("리워드", "[" + res.getRewardId() + "] " + res.getRewardName())
                .addRow("신청 개수", res.getRewardCount() + "개")
                .addRow("후원 금액", MONEY.format(res.getAmount()) + "원")
                .addRow("남은 수량", res.getRemainQty() + "개")
                .addRow("신청 시간", res.getSupportedAt())
                .print();
    }

    /**
     * 리워드 취소 입력. 후원 내역 표에서 본 후원 ID 를 입력받는다. 0이면 그만두고 null.
     * (이벤트 흐름: 후원 내역 조회 → 취소할 후원 선택 → 취소)
     */
    public CancelSupportRequest inputCancelSupport() {
        System.out.println("\n========== 리워드 취소 ==========");
        int supportId = in.number("취소할 후원 ID (0: 돌아가기): ");
        if (supportId <= 0) {
            return null;
        }
        if (!in.yes("후원 ID " + supportId + " 을(를) 정말 취소하시겠습니까?")) {
            System.out.println("취소를 그만두었습니다.");
            return null;
        }
        return new CancelSupportRequest(supportId);
    }

    // 리워드 취소 성공 결과 출력
    public void printCancelSupport(CancelSupportResponse res) {
        System.out.println("\n========== 리워드 취소 결과 ==========");
        new TablePrinter("항목", "내용")
                .addRow("후원 ID", res.getSupportId())
                .addRow("프로젝트", "[" + res.getProjectId() + "] " + res.getProjectName())
                .addRow("리워드", "[" + res.getRewardId() + "] " + res.getRewardName())
                .addRow("취소 개수", res.getRewardCount() + "개")
                .addRow("환불 금액", MONEY.format(res.getRefundAmount()) + "원")
                .addRow("남은 수량", res.getRemainQty() + "개")
                .addRow("취소 시간", res.getCanceledAt())
                .print();
    }
}
