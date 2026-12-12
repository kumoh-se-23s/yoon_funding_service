package server.persistence.provider;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.jdbc.SQL;

public class LikeSqlProvider {

    /**
     * 요청한 서포터의 users 행을 잠근다 (SELECT ... FOR UPDATE).
     * 같은 서포터가 좋아요 버튼을 동시에 여러 번 보내도 한 번에 하나씩 처리되게 하기 위함이다.
     */
    public String lockUser(@Param("userId") Long userId) {
        return new SQL()
                .SELECT("user_id")
                .FROM("users")
                .WHERE("user_id = #{userId}")
                .toString()
                + " FOR UPDATE";
    }

    public String findLikeForUpdate(@Param("userId") Long userId, @Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("like_id", "user_id", "project_id", "created_at")
                .FROM("interest")
                .WHERE("user_id = #{userId}", "project_id = #{projectId}")
                .toString()
                + " FOR UPDATE";
    }

    public String insertLike() {
        return new SQL()
                .INSERT_INTO("interest")
                .VALUES("user_id", "#{like.userId}")
                .VALUES("project_id", "#{like.projectId}")
                .VALUES("created_at", "#{like.createdAt}")
                .toString();
    }

    public String deleteLike(@Param("likeId") Long likeId, @Param("userId") Long userId) {
        return new SQL()
                .DELETE_FROM("interest")
                .WHERE("like_id = #{likeId}", "user_id = #{userId}")
                .toString();
    }

    public String countByProject(@Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("COUNT(*)")
                .FROM("interest")
                .WHERE("project_id = #{projectId}")
                .toString();
    }

    public String findLike(@Param("userId") Long userId, @Param("projectId") Long projectId) {
        return new SQL()
                .SELECT("like_id", "user_id", "project_id", "created_at")
                .FROM("interest")
                .WHERE("user_id = #{userId}", "project_id = #{projectId}")
                .toString();
    }
}
