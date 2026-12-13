package server.persistence.mapper;

import org.apache.ibatis.annotations.*;
import server.persistence.dto.ProjectDetailDTO;
import server.persistence.dto.ProjectImageDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.RewardStockDTO;
import server.persistence.provider.ProjectDetailSqlProvider;

import java.util.List;
import global.protocol.dto.ProjectDetailResponse.ProjectImageItem;

/**
 * 프로젝트 상세보기
 *
 *  - SQL 문    : ProjectDetailSqlProvider
 */
public interface ProjectDetailMapper {

    @SelectProvider(type = ProjectDetailSqlProvider.class, method = "findProjectDetail")
    @Results(id = "projectDetailMap", value = {
            @Result(property = "projectId", column = "project_id", id = true),
            @Result(property = "makerId", column = "maker_id"),
            @Result(property = "makerNickname", column = "maker_nickname"),
            @Result(property = "title", column = "title"),
            @Result(property = "subtitle", column = "subtitle"),
            @Result(property = "introduction", column = "introduction"),
            @Result(property = "itemInfo", column = "item_info"),
            @Result(property = "goalAmount", column = "goal_amount"),
            @Result(property = "category", column = "category"),
            @Result(property = "fundingStartAt", column = "funding_start_at"),
            @Result(property = "fundingEndAt", column = "funding_end_at"),
            @Result(property = "paymentDueAt", column = "payment_due_at"),
            @Result(property = "deliveryStartAt", column = "delivery_start_at"),
            @Result(property = "approvalStatus", column = "approval_status"),
            @Result(property = "progressStatus", column = "progress_status"),
            @Result(property = "currentAmount", column = "current_amount"),
            @Result(property = "supporterCount", column = "supporter_count"),
            @Result(property = "likeCount", column = "like_count")
    })
    ProjectDetailDTO findProjectDetail(@Param("projectId") Long projectId);

    @SelectProvider(type = ProjectDetailSqlProvider.class, method = "findRewardsWithStock")
    @Results(id = "rewardStockMap", value = {
            @Result(property = "rewardId", column = "reward_id", id = true),
            @Result(property = "projectId", column = "project_id"),
            @Result(property = "title", column = "title"),
            @Result(property = "content", column = "content"),
            @Result(property = "price", column = "price"),
            @Result(property = "totalCount", column = "total_count"),
            @Result(property = "soldOutStatus", column = "sold_out_status"),
            @Result(property = "appliedCount", column = "applied_count")
    })
    List<RewardStockDTO> findRewardsWithStock(@Param("projectId") Long projectId);

    @SelectProvider(type = ProjectDetailSqlProvider.class, method = "findImageAccess")
    @ResultMap("projectDetailMap")
    ProjectDetailDTO findImageAccess(@Param("projectId") long projectId);

    @SelectProvider(type = ProjectDetailSqlProvider.class, method = "findRewardImage")
    @Results({
            @Result(property = "rewardId", column = "reward_id", id = true),
            @Result(property = "imgBlob", column = "img_blob")
    })
    RewardDTO findRewardImage(@Param("projectId") long projectId, @Param("rewardId") long rewardId);

    @SelectProvider(type = ProjectDetailSqlProvider.class, method = "findProjectImage")
    @Results(id = "projectImageMap", value = {
            @Result(property = "imageId", column = "image_id", id = true),
            @Result(property = "imgBlob", column = "img_blob")
    })
    ProjectImageDTO findProjectImage(@Param("projectId") long projectId);

    @Select("""
            SELECT image_id, img_blob
            FROM project_image
            WHERE project_id = #{projectId} AND image_id = #{imageId}
            """)
    @ResultMap("projectImageMap")
    ProjectImageDTO findProjectImageById(@Param("projectId") long projectId,
                                         @Param("imageId") long imageId);

    @Select("""
            SELECT image_id, is_thumbnail, sort_order
            FROM project_image
            WHERE project_id = #{projectId}
            ORDER BY sort_order, image_id
            """)
    @ConstructorArgs({
            @Arg(column = "image_id", javaType = long.class, id = true),
            @Arg(column = "is_thumbnail", javaType = boolean.class),
            @Arg(column = "sort_order", javaType = int.class)
    })
    List<ProjectImageItem> findProjectImages(@Param("projectId") long projectId);
}
