package server.persistence.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import server.persistence.dto.ProjectDTO;

import java.util.List;

public interface ProjectListMapper {
    @Select("""
        <script>
        SELECT p.*,
               COALESCE(f.funded_amount, 0) AS funded_amount,
               COALESCE(l.like_count, 0) AS like_count
        FROM project p
        LEFT JOIN (
            SELECT r.project_id, SUM(r.price * s.reward_count) AS funded_amount
            FROM reward r
            JOIN support s ON s.reward_id = r.reward_id
            WHERE s.cancel_status = FALSE
            GROUP BY r.project_id
        ) f ON f.project_id = p.project_id
        LEFT JOIN (
            SELECT project_id, COUNT(*) AS like_count
            FROM interest
            GROUP BY project_id
        ) l ON l.project_id = p.project_id
        WHERE p.approval_status = 'approved'

        <if test="category != null">
            AND p.category = #{category}
        </if>
        <choose>
            <when test="fundingStatus == 1">
                AND p.progress_status = 'ongoing'
            </when>
            <when test="fundingStatus == 2">
                AND p.progress_status IN ('success', 'fail')
            </when>
        </choose>
        <if test="keyword != null and keyword != ''">
            AND LOCATE(#{keyword}, p.title) &gt; 0
        </if>

        ORDER BY
        <choose>
            <when test="sort == 2">
                funded_amount DESC, p.project_id DESC
            </when>
            <when test="sort == 3">
                CASE WHEN p.progress_status = 'ongoing'
                          AND p.funding_end_at &gt; CURRENT_TIMESTAMP
                     THEN 0 ELSE 1 END,
                CASE WHEN p.funding_end_at IS NULL THEN 1 ELSE 0 END,
                p.funding_end_at ASC, p.project_id DESC
            </when>
            <when test="sort == 4">
                like_count DESC, p.project_id DESC
            </when>
            <otherwise>p.project_id DESC</otherwise>
        </choose>
        </script>
        """)
    List<ProjectDTO> findByFilter(@Param("category") String category,
                                  @Param("fundingStatus") int fundingStatus,
                                  @Param("sort") int sort,
                                  @Param("keyword") String keyword);
}