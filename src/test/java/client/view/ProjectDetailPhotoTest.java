package client.view;

import global.protocol.dto.GetProjectImageRequest;
import global.protocol.dto.GetRewardImageRequest;
import global.protocol.dto.ProjectDetailResponse;
import global.protocol.dto.ProjectImageResponse;
import global.protocol.dto.RewardImageResponse;
import global.protocol.dto.item.RewardItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class ProjectDetailPhotoTest {
    private final ProjectDetailResponse detail = ProjectDetailResponse.builder().projectId(45L).title("텀블러")
            .rewards(List.of(
                    RewardItem.builder().rewardId(91L).rewardName("단품").price(15000).soldOut(true).build(),
                    RewardItem.builder().rewardId(7L).rewardName("세트").price(25000).build()))
            .build();

    @Test
    void 목록_번호로만_선택하고_같은_목록에서_다른_리워드도_조회한다() {
        List<GetRewardImageRequest> requests = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        List<Byte> previews = new ArrayList<>();
        var input = new ConsoleInput(new Scanner("문자\n-1\n7\n3\n2\n1\n0\n"));
        var view = new ProjectDetailClientView(input, (title, data) -> {
            titles.add(title);
            previews.add(data[0]);
        });
        view.browseRewardImages(detail, req -> {
            requests.add(req);
            return new RewardImageResponse(new byte[]{(byte) req.rewardId()});
        });
        assertEquals(List.of(new GetRewardImageRequest(45, 7), new GetRewardImageRequest(45, 91)), requests);
        assertEquals(List.of((byte) 7, (byte) 91), previews);
        assertTrue(titles.get(0).contains("세트"));
        assertTrue(titles.get(1).contains("단품"));
    }

    @Test
    void 사진이_없는_경우에도_다음_선택이_가능하다() {
        List<String> titles = new ArrayList<>();
        var view = new ProjectDetailClientView(new ConsoleInput(new Scanner("1\n2\n0\n")),
                (title, data) -> titles.add(title));
        view.browseRewardImages(detail, req -> req.rewardId() == 91 ? null : new RewardImageResponse(new byte[]{7}));
        assertEquals(1, titles.size());
        assertTrue(titles.get(0).contains("세트"));
    }

    @Test
    void 빈_목록이나_돌아가기에서는_사진을_요청하지_않는다() {
        var view = new ProjectDetailClientView(new ConsoleInput(new Scanner("0\n")),
                (title, data) -> fail());
        view.browseRewardImages(ProjectDetailResponse.builder().build(), req -> fail());
        view.browseRewardImages(detail, req -> fail());
    }

    @Test
    void 대표_사진은_현재_프로젝트_ID만_요청한다() {
        List<String> titles = new ArrayList<>();
        var view = new ProjectDetailClientView(new ConsoleInput(new Scanner("")), (title, data) -> titles.add(title));
        view.showProjectImage(detail, req -> null);
        view.showProjectImage(detail, req -> {
            assertEquals(new GetProjectImageRequest(45), req);
            return new ProjectImageResponse(new byte[]{1});
        });
        assertEquals(1, titles.size());
        assertTrue(titles.get(0).contains("텀블러"));
    }
}
