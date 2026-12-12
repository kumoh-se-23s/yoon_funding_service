package client.view;

import global.protocol.ErrorCode;
import global.protocol.SuccessCode;

/**
 * 서버 응답의 성공/실패 안내를 출력하는 공통 화면.
 * 실패 시 서버가 보낸 ErrorCode 의 메시지(실패 사유)를 그대로 보여준다.
 */
public final class ResultView {

    private ResultView() {
    }

    public static void success(SuccessCode code) {
        System.out.println("[성공] " + code.getMessage());
    }

    public static void error(ErrorCode code) {
        System.out.println("[실패] " + code.getMessage() + " (코드 " + code.getCode() + ")");
    }
}
