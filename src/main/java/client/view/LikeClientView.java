package client.view;

import global.protocol.dto.ToggleLikeRequest;
import global.protocol.dto.ToggleLikeResponse;

/**
 * [클라이언트] 좋아요 화면 (서포터)
 * 이벤트 흐름: 프로젝트 상세보기 → 좋아요 옵션 선택 → 결과 출력
 * 상세보기 화면이 이미 프로젝트 ID 를 알고 있으므로 입력을 따로 받지 않는다.
 */
public class LikeClientView {

    public ToggleLikeRequest makeToggleLike(long projectId) {
        return new ToggleLikeRequest(projectId);
    }

    public void printToggleLike(ToggleLikeResponse res) {
        System.out.println();
        System.out.println(res.isLiked()
                ? "[좋아요] '" + res.getProjectName() + "' 프로젝트에 좋아요를 눌렀습니다."
                : "[좋아요 취소] '" + res.getProjectName() + "' 프로젝트의 좋아요를 취소했습니다.");
        new TablePrinter("프로젝트", "내 좋아요", "좋아요 수", "처리 시각")
                .alignRight(2)
                .addRow("[" + res.getProjectId() + "] " + res.getProjectName(),
                        likeMark(res.isLiked()),
                        res.getLikeCount() + "개",
                        res.getProcessedAt())
                .print();
    }

    static String likeMark(boolean liked) {
        return liked ? "누름" : "안 누름";
    }
}
