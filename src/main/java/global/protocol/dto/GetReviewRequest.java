package funding.global.protocol.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [요청] 리뷰 조회 - 프로젝트의 리뷰 전체 (모든 사용자)
 * command: GET_REVIEW   방향: 클라이언트 -> 서버
 *
 * 이벤트 흐름: 마감된 프로젝트 목록 -> 프로젝트 선택 -> 옵션(상세보기/리뷰보기) -> 리뷰보기
 * 마감된 프로젝트만 조회할 수 있다. 마감 전이면 PROJECT_NOT_CLOSED 로 실패한다.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GetReviewRequest {
    /** 리뷰를 볼 프로젝트 ID */
    private long projectId;
}
