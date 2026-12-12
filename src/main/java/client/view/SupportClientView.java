package client.view;

import global.protocol.dto.CancelSupportRequest;
import global.protocol.dto.CancelSupportResponse;
import global.protocol.dto.SupportRewardRequest;
import global.protocol.dto.SupportRewardResponse;

import java.text.DecimalFormat;

/**
 * [클라이언트] 리워드 신청 / 취소 화면 (서포터)
 *
 * 이벤트 흐름: 프로젝트 조회 → 프로젝트 상세보기(리워드 표) → 리워드 신청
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
