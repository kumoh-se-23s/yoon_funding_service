package global.network;

// 처리 실패할 때 (Type 결과, Code 실패) 데이터에 ErrorCode 번호만 담아서 보냄
public record ResultBody(int errorCode) { }
