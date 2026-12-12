package server.persistence.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;


@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewWithNickNameDTO {
    private Long reviewId;
    private Long supportId;


    private Long supporterId;
    private String supporterNickname;

    private String rewardTitle;

    // 별점 DECIMAL(2,1)
    private BigDecimal score;
    private String content;
    private LocalDateTime createdAt;
}
