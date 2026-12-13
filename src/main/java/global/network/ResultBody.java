package global.network;

/**
 * 결과(Type 0x3) 메시지의 바디.
 * 실패(Code 0x02) 일 때 errorCode 에 global.protocol.ErrorCode 의 번호(예: 4303)를 담는다.
 */
public record ResultBody(int errorCode) { }
