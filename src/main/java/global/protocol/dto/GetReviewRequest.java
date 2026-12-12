package global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리뷰 조회 - 프로젝트에 서포터들이 남긴 리뷰 전체 (메이커)
 * HandlingCode: GET_REVIEW   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: (메이커) 마감된 프로젝트 목록 -> 프로젝트 선택 -> 옵션(상세보기/리뷰보기) -> 리뷰보기
 *
 * - 메이커 ID(토큰)는 보내지 않는다. 서버가 세션의 로그인 사용자로 "본인 프로젝트인지" 검사한다.
 * - 마감된(성공/실패) 프로젝트만 조회할 수 있다.
 *
 * 실패 유형(ErrorCode): ONLY_MAKER (메이커가 아님 / 본인 프로젝트가 아님),
 *                     PROJECT_NOT_FOUND (등록하지 않은 프로젝트 ID),
 *                     PROJECT_NOT_CLOSED (마감된 프로젝트가 아님)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GetReviewRequest {
    private long projectId;
}
