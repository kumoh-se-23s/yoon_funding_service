package global.protocol.dto;

import java.util.ArrayList;
import java.util.List;

import global.protocol.dto.item.RewardItem;
import global.protocol.type.DetailAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 프로젝트 상세보기 성공
 * HandlingCode: PROJECT_DETAIL   SuccessCode: PROJECT_DETAIL_OK   방향: 서버 -> 클라이언트
 *
 * 유저 유형별로 달라지는 항목
 *  - showLike / liked                     : 서포터에게만 보낸다 (그 외에는 showLike=false, liked=false)
 *  - showApprovalStatus / approvalStatus  : 진행 상태가 준비 중(ready)이고, 보는 사람이 그 프로젝트의 메이커일 때만
 *                                           (그 외에는 showApprovalStatus=false, approvalStatus="")
 *  - availableActions                     : 상세보기 다음에 고를 수 있는 동작 (DetailAction 참고)
 *
 * 상태 값은 DB 값 그대로 보낸다.
 *   progressStatus : ready / ongoing / success / fail
 *   approvalStatus : awaiting / approved / unapproved
 *   category       : tech / fashion / beauty / food / living / hobby / pet / culture
 * 날짜는 "yyyy-MM-dd", 값이 없으면 "".
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDetailResponse {
    private long projectId;
    @Builder.Default
    private String title = "";
    @Builder.Default
    private String subtitle = "";

    private long makerId;
    @Builder.Default
    private String makerNickname = "";

    @Builder.Default
    private String category = "";
    @Builder.Default
    private String introduction = "";

    @Builder.Default
    private String itemInfo = "";

    private long goalAmount;
    private long currentAmount;
    // 달성률 % (소수점 버림)
    private int achievementRate;
    // 후원자 수 (취소 제외, 같은 사람은 1명)
    private int supporterCount;
    private int likeCount;

    @Builder.Default
    private String fundingStartAt = "";
    @Builder.Default
    private String fundingEndAt = "";
    @Builder.Default
    private String paymentDueAt = "";
    @Builder.Default
    private String deliveryStartAt = "";

    @Builder.Default
    private String progressStatus = "";

    // 심사 상태를 화면에 보여 주는가 (준비 중 + 프로젝트 메이커)
    private boolean showApprovalStatus;
    @Builder.Default
    private String approvalStatus = "";

    // 좋아요 상태를 화면에 보여 주는가 (서포터)
    private boolean showLike;
    // 내가 좋아요를 눌렀는가 (showLike=true 일 때만 의미 있음)
    private boolean liked;

    // 리워드 목록 (가격 낮은 순)
    @Builder.Default
    private List<RewardItem> rewards = new ArrayList<>();

    @Builder.Default
    private List<ProjectImageItem> projectImages = new ArrayList<>();

    // 상세보기 다음에 고를 수 있는 동작
    @Builder.Default
    private List<DetailAction> availableActions = new ArrayList<>();

    public List<Long> getProjectImageIds() {
        return projectImages.stream().map(ProjectImageItem::imageId).toList();
    }

    public record ProjectImageItem(long imageId, boolean thumbnail, int sortOrder) { }
}
