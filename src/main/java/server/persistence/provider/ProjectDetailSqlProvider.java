package server.persistence.provider;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.jdbc.SQL;


public class ProjectDetailSqlProvider {

    public String findProjectDetail(@Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("p.project_id", "p.user_id AS maker_id", "u.nickname AS maker_nickname",
                        "p.title", "p.subtitle", "p.introduction", "p.item_info", "p.goal_amount", "p.category",
                        "p.funding_start_at", "p.funding_end_at", "p.payment_due_at", "p.delivery_start_at",
                        "p.approval_status", "p.progress_status")
                .SELECT("(SELECT COALESCE(SUM(r.price * s.reward_count), 0)"
                        + " FROM support s JOIN reward r ON r.reward_id = s.reward_id"
                        + " WHERE r.project_id = p.project_id AND s.cancel_status = FALSE) AS current_amount")
                .SELECT("(SELECT COUNT(DISTINCT s.user_id)"
                        + " FROM support s JOIN reward r ON r.reward_id = s.reward_id"
                        + " WHERE r.project_id = p.project_id AND s.cancel_status = FALSE) AS supporter_count")
                .SELECT("(SELECT COUNT(*) FROM interest i WHERE i.project_id = p.project_id) AS like_count")
                .FROM("project p")
                .JOIN("users u ON u.user_id = p.user_id")
                .WHERE("p.project_id = #{projectId}")
                .toString();
    }


    public String findRewardsWithStock(@Param("projectId") Long projectId) {
        return rewardStockSelect()
                .WHERE("r.project_id = #{projectId}")
                .GROUP_BY("r.reward_id", "r.project_id", "r.title", "r.content", "r.price", "r.total_count", "r.sold_out_status")
                .ORDER_BY("r.price", "r.reward_id")
                .toString();
    }

    private SQL rewardStockSelect() {
        return new SQL()
                .SELECT("r.reward_id", "r.project_id", "r.title", "r.content", "r.price", "r.total_count", "r.sold_out_status",
                        "COALESCE(SUM(CASE WHEN s.cancel_status = FALSE THEN s.reward_count ELSE 0 END), 0) AS applied_count")
                .FROM("reward r")
                .LEFT_OUTER_JOIN("support s ON s.reward_id = r.reward_id");
    }
}
