package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리뷰와 별점 등록 (서포터)
 * HandlingCode: WRITE_REVIEW   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 후원 내역 조회(MY_SUPPORT_LIST) -> "작성 가능" 후원 선택 -> 리뷰 등록
 * 리워드명/프로젝트는 supportId 로 서버가 알 수 있으므로 보내지 않는다.
 * 서포터 ID(토큰)도 보내지 않는다. 서버가 세션의 로그인 사용자로 "본인 후원인지" 검사한다.
 *
 * 실패 유형(ErrorCode): ONLY_SUPPORTER,
 *                     INVALID_INPUT (리뷰 내용 없음 / 별점 1~5 밖),
 *                     SUPPORT_NOT_FOUND (없는 후원 ID / 본인 후원 아님 / 취소된 후원),
 *                     PROJECT_NOT_SUCCESS (펀딩 성공한 프로젝트가 아님),
 *                     ALREADY_REVIEWED (후원 1건당 리뷰 1개)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WriteReviewRequest {
    private long supportId;

    // 별점 1~5 (정수)
    private int rating;

    // 리뷰 내용 (빈 문자열이면 INVALID_INPUT)
    @Builder.Default
    private String content = "";
}
