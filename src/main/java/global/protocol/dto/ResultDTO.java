package global.protocol.dto;

/** 추가로 돌려줄 값이 없는 작업의 성공 응답. 실패는 예외로 전달한다. */
public record ResultDTO(boolean success) { }
