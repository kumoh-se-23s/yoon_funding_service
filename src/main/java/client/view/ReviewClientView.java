package client.view;

import global.protocol.dto.GetReviewRequest;
import global.protocol.dto.GetReviewResponse;
import global.protocol.dto.item.ReviewItem;
import global.protocol.dto.WriteReviewRequest;
import global.protocol.dto.WriteReviewResponse;

import java.text.DecimalFormat;

/**
 * [클라이언트] 리뷰 화면
 *  - 리뷰/별점 등록 (서포터) : 후원 내역 조회 → "작성 가능" 후원 선택 → 리뷰 등록
 *  - 리뷰 조회 (메이커)       : 마감 프로젝트 선택 → 리뷰보기 → 평균 별점 + 리뷰 표
 */
public class ReviewClientView {

    private final ConsoleInput in;

    public ReviewClientView(ConsoleInput in) {
        this.in = in;
    }

    // 리뷰 등록 입력. 후원 ID 에 0을 입력하면 그만두고 null.
    public WriteReviewRequest inputWriteReview() {
        System.out.println("\n========== 리뷰/별점 등록 ==========");
        System.out.println("* 펀딩에 성공한 프로젝트의 후원만 리뷰를 등록할 수 있습니다. (후원 내역의 '작성 가능')");
        int supportId = in.number("리뷰를 쓸 후원 ID (0: 돌아가기): ");
        if (supportId <= 0) {
            return null;
        }
        int rating = in.number("별점 (1~5): ", 1, 5);

        String content;
        while (true) {
            content = in.line("리뷰 내용: ");
            if (!content.isBlank()) break;
            System.out.println("  리뷰 내용을 입력해 주세요.");
        }

        return WriteReviewRequest.builder()
                .supportId(supportId)
                .rating(rating)
                .content(content)
                .build();
    }

    // 리뷰 등록 성공 결과 출력
    public void printWriteReview(WriteReviewResponse res) {
        System.out.println("\n========== 리뷰 등록 결과 ==========");
        new TablePrinter("항목", "내용")
                .addRow("리뷰 ID", res.getReviewId())
                .addRow("프로젝트", "[" + res.getProjectId() + "] " + res.getProjectName())
                .addRow("리워드", res.getRewardName())
                .addRow("별점", stars(res.getRating()) + " (" + res.getRating() + "점)")
                .addRow("리뷰", res.getContent())
                .addRow("등록 시간", res.getCreatedAt())
                .print();
    }

    // 리뷰 조회 (메이커)

    // 리뷰 조회 입력. 0을 입력하면 그만두고 null. (메이커의 마감 프로젝트 화면에서 호출)
    public GetReviewRequest inputGetReview() {
        System.out.println("\n========== 프로젝트 리뷰 조회 ==========");
        System.out.println("* 내가 등록한 프로젝트 중 마감(성공/실패)된 프로젝트의 리뷰만 볼 수 있습니다.");
        int projectId = in.number("리뷰를 볼 프로젝트 ID (0: 돌아가기): ");
        return projectId <= 0 ? null : new GetReviewRequest(projectId);
    }

    // 리뷰 조회 결과: 요약 + 리뷰 표 + (표에서 잘린) 리뷰 전체 내용
    public void printGetReview(GetReviewResponse res) {
        System.out.println("\n========== 리뷰 목록 ==========");
        System.out.println("프로젝트 : [" + res.getProjectId() + "] " + res.getProjectName());
        System.out.println("평균 별점: " + stars((int) Math.round(res.getAverageRating()))
                + " " + RATING.format(res.getAverageRating()) + " / 5  (리뷰 " + res.getTotalCount() + "건)");

        TablePrinter table = new TablePrinter("리뷰ID", "서포터", "리워드", "별점", "리뷰", "작성일")
                .alignRight(0, 3);
        for (ReviewItem r : res.getReviews()) {
            table.addRow(r.getReviewId(),
                    r.getSupporterNickname() + "(" + r.getSupporterId() + ")",
                    r.getRewardName(),
                    RATING.format(r.getRating()),
                    r.getContent(),
                    shortDate(r.getCreatedAt()));
        }
        table.print();

        // 표의 리뷰 칸은 길면 잘리므로, 잘린 리뷰만 전체 내용을 아래에 다시 보여준다.
        boolean header = false;
        for (ReviewItem r : res.getReviews()) {
            if (TablePrinter.displayWidth(r.getContent()) <= TablePrinter.MAX_CELL_WIDTH) continue;
            if (!header) {
                System.out.println("\n[리뷰 전체 내용]");
                header = true;
            }
            System.out.println("- 리뷰 " + r.getReviewId() + " (" + r.getSupporterNickname() + "): " + r.getContent());
        }
    }

    // "yyyy-MM-dd HH:mm:ss" → "yyyy-MM-dd HH:mm"
    private static String shortDate(String dateTime) {
        return dateTime != null && dateTime.length() >= 16 ? dateTime.substring(0, 16) : dateTime;
    }

    // 별점 표시 형식 (4 → 4.0, 4.5 → 4.5)
    private static final DecimalFormat RATING = new DecimalFormat("0.0");

    static String stars(int rating) {
        int r = Math.max(0, Math.min(5, rating));
        return "[" + "*".repeat(r) + "-".repeat(5 - r) + "]";
    }
}
