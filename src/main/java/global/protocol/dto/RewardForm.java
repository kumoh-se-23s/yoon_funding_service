package global.protocol.dto;

/** 수정 시 기존 이미지도 함께 전달한다. */
public record RewardForm(
        String title, String content, byte[] imgBlob, Integer totalCount, Long price) { }
