package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리뷰와 별점 등록 (서포터)
 * command: WRITE_REVIEW   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 후원 내역 조회(MY_SUPPORT_LIST) -> reviewable 항목 선택 -> 리뷰 등록
 * 리워드명은 supportId로 서버가 알 수 있으므로 보내지 않는다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WriteReviewRequest {
    /** 리뷰를 쓸 후원 ID */
    private long supportId;
    /** 별점 1~5 */
    private int rating;
    /** 리뷰 내용 (빈 문자열이면 INVALID_INPUT) */
    private String content = "";
}
