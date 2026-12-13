package global.protocol.dto.item;

/** 메이커가 리워드를 수정할 때 필요한 이미지까지 포함한다. */
public record MakerRewardItem(
        Long rewardId, Long projectId, String title, String content, byte[] imgBlob,
        Integer totalCount, Long price, boolean soldOutStatus) { }
