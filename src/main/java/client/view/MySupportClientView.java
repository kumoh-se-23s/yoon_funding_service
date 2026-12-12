package client.view;

import global.protocol.type.FundingState;
import global.protocol.dto.MySupportListRequest;
import global.protocol.dto.MySupportListResponse;
import global.protocol.dto.item.SupportItem;
import global.protocol.type.SupportListFilter;

/**
 * [클라이언트] 후원 내역 조회 화면 (서포터 마이페이지)
 *
 * 이벤트 흐름: 마이페이지 → 후원 내역 조회 → (표에서 후원 선택) → 리워드 취소 / 리뷰 등록
 *  - inputMySupportList(): 필터(전체/진행중/마감)를 골라 요청 DTO 를 만든다.
 *  - printMySupportList(): 응답을 표(table)로 출력한다.
 */
public class MySupportClientView {

    private final ConsoleInput in;

    public MySupportClientView(ConsoleInput in) {
        this.in = in;
    }

    public MySupportListRequest inputMySupportList() {
        System.out.println("\n========== 후원 내역 조회 ==========");
        System.out.println("1. 전체   2. 진행 중   3. 마감");
        int menu = in.number("선택: ", 1, 3);
        SupportListFilter filter = switch (menu) {
            case 2 -> SupportListFilter.ONGOING;
            case 3 -> SupportListFilter.CLOSED;
            default -> SupportListFilter.ALL;
        };
        return new MySupportListRequest(filter);
    }

    // 후원 내역을 표로 출력
    public void printMySupportList(MySupportListResponse res) {
        System.out.println("\n========== 나의 후원 내역 (" + filterName(res.getFilter()) + ") ==========");

        TablePrinter table = new TablePrinter(
                "후원ID", "프로젝트", "리워드", "개수", "후원 금액", "신청일", "진행상태", "펀딩상태", "리뷰")
                .alignRight(0, 3, 4);

        for (SupportItem item : res.getItems()) {
            FundingState state = FundingState.valueOf(item.getFundingState());
            table.addRow(
                    item.getSupportId(),
                    "[" + item.getProjectId() + "] " + item.getProjectName(),
                    item.getRewardName(),
                    item.getRewardCount(),
                    SupportClientView.MONEY.format(item.getAmount()) + "원",
                    shortDate(item.getSupportedAt()),
                    state.isClosed() ? "마감" : "진행중",
                    fundingName(state),
                    reviewName(item));
        }
        table.print();

        System.out.println("총 " + res.getItems().size() + "건, 후원 금액 합계 "
                + SupportClientView.MONEY.format(res.getTotalAmount()) + "원");
        System.out.println("* 진행중인 후원은 취소할 수 있고, 펀딩에 성공한 후원은 리뷰를 등록할 수 있습니다.");
    }


    private static String filterName(SupportListFilter f) {
        if (f == null) return "전체";
        return switch (f) {
            case ALL -> "전체";
            case ONGOING -> "진행 중";
            case CLOSED -> "마감";
        };
    }

    private static String fundingName(FundingState s) {
        return switch (s) {
            case ONGOING -> "진행중";
            case SUCCESS -> "성공";
            case FAILED -> "실패";
        };
    }

    // 리뷰 칸: 작성 완료 / 작성 가능(성공 & 미작성) / -
    private static String reviewName(SupportItem item) {
        if (item.isReviewed()) return "작성 완료";
        if (item.isReviewable()) return "작성 가능";
        return "-";
    }

    // "yyyy-MM-dd HH:mm:ss" → "yyyy-MM-dd HH:mm" (표 폭을 줄이려고 초를 뺀다)
    private static String shortDate(String dateTime) {
        return dateTime != null && dateTime.length() >= 16 ? dateTime.substring(0, 16) : dateTime;
    }
}
