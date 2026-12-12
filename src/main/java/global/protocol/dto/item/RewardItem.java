package global.protocol.dto.item;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 리워드 한 건. ProjectDetailResponse 안에서만 사용한다. (리워드 사진은 보내지 않는다)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RewardItem {
    private long rewardId;
    @Builder.Default
    private String rewardName = "";
    @Builder.Default
    private String content = "";

    private long price;

    /** 신청된 개수 (취소 제외) */
    private int appliedCount;
    /** 총 수량 */
    private int totalCount;
    /** 남은 수량 = totalCount - appliedCount */
    private int remainCount;

    /** 소진 여부 */
    private boolean soldOut;
}
