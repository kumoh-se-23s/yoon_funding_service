package server.persistence.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * 후원 내역 조회 결과 한 행 (support + reward + project + review 조인 결과).
 * SupportMapper 의 결과 매핑 "mySupportMap" 으로 채워진다.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MySupportDTO {
    private Long supportId;
    private Long userId;

    private Long projectId;
    private String projectTitle;
    /** 프로젝트 진행 상태 (ready / ongoing / success / fail) */
    private String progressStatus;

    private Long rewardId;
    private String rewardTitle;
    private Long price;

    private Integer rewardCount;
    private LocalDateTime processedAt;

    /** 취소 여부 (후원 내역 조회는 취소 제외 조건이라 항상 false) */
    private boolean cancelStatus;

    /** 이 후원에 리뷰가 있으면 review_id, 없으면 null */
    private Long reviewId;
}
