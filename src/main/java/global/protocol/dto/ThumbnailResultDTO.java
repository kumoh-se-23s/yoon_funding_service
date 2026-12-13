package global.protocol.dto;

/** 대표 이미지 원본 바이트. 대표 이미지가 없으면 imgBlob은 null이다. */
public record ThumbnailResultDTO(byte[] imgBlob) { }
