package global.protocol.dto;

import java.util.ArrayList;
import java.util.List;

import global.protocol.dto.item.ReviewItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 리뷰 조회 성공 - 프로젝트 요약 + 리뷰 전체 목록 (최신순)
 * HandlingCode: GET_REVIEW   SuccessCode: GET_REVIEW_OK   방향: 서버 -> 클라이언트
 *
 * 리뷰가 하나도 없으면 totalCount=0, reviews 는 빈 목록이다 (실패가 아니다).
 *
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetReviewResponse {
    private long projectId;
    @Builder.Default
    private String projectName = "";

    /** 프로젝트 평균 별점 (소수 첫째 자리, 리뷰가 없으면 0.0) */
    private double averageRating;

    /** 프로젝트의 전체 리뷰 수 (reviews.size()와 같다) */
    private int totalCount;

    /** 리뷰 목록 - 작성일 최신순 */
    @Builder.Default
    private List<ReviewItem> reviews = new ArrayList<>();
}
