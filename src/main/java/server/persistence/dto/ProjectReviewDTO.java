package server.persistence.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 프로젝트 리뷰 조회 결과 한 행 (review + support + users + reward 조인 결과).
 * ReviewMapper 의 결과 매핑 "projectReviewMap" 으로 채워진다.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectReviewDTO {
    private Long reviewId;
    private Long supportId;

    /** 리뷰를 쓴 서포터 */
    private Long supporterId;
    private String supporterNickname;

    private String rewardTitle;

    /** 별점 DECIMAL(2,1) */
    private BigDecimal score;
    private String content;
    private LocalDateTime createdAt;
}
