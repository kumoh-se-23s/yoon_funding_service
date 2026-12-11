package funding.global.protocol.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리뷰 조회 성공 - 프로젝트 요약 + 리뷰 전체 목록
 * command: GET_REVIEW   방향: 서버 -> 클라이언트
 *
 * 리뷰는 최신순으로 정렬해서 보낸다. 리뷰가 하나도 없으면 totalCount=0, reviews는 빈 목록이다
 * (실패가 아니다).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GetReviewResponse {
    /** 프로젝트 ID */
    private long projectId;
    /** 프로젝트 평균 별점 (리뷰가 없으면 0.0) */
    private double averageRating;
    /** 프로젝트의 전체 리뷰 수 (reviews.size()와 같다) */
    private int totalCount;
    /** 리뷰 목록 (최신순) */
    private List<ReviewItem> reviews = new ArrayList<>();
}
