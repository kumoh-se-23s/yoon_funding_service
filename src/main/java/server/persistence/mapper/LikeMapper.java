package server.persistence.mapper;

import org.apache.ibatis.annotations.*;
import server.persistence.dto.InterestDTO;
import server.persistence.provider.LikeSqlProvider;

/**
 * 좋아요(interest 테이블) MyBatis Mapper - 어노테이션 기반 (mapper.xml 사용 안 함)
 *
 *  - SQL 문         : LikeSqlProvider
 *  - DML 결과 식별자 : 등록은 @SelectKey 로 새 like_id,
 *                     취소는 잠금 조회로 얻은 like_id 로 지운다 (@SelectKey 는 DELETE 에 적용되지 않음)
 *
 * 결과 타입 InterestDTO 는 기존 DTO 를 수정 없이 그대로 사용한다.
 */
public interface LikeMapper {

    // 서포터 행 잠금.
    @SelectProvider(type = LikeSqlProvider.class, method = "lockUser")
    Long lockUser(@Param("userId") Long userId);

    @SelectProvider(type = LikeSqlProvider.class, method = "findLikeForUpdate")
    @Results(id = "likeMap", value = {
            @Result(property = "likeId", column = "like_id", id = true),
            @Result(property = "userId", column = "user_id"),
            @Result(property = "projectId", column = "project_id"),
            @Result(property = "createdAt", column = "created_at")
    })
    InterestDTO findLikeForUpdate(@Param("userId") Long userId, @Param("projectId") Long projectId);

    @SelectProvider(type = LikeSqlProvider.class, method = "findLike")
    @ResultMap("likeMap")
    InterestDTO findLike(@Param("userId") Long userId, @Param("projectId") Long projectId);


    @InsertProvider(type = LikeSqlProvider.class, method = "insertLike")
    @SelectKey(statement = "SELECT LAST_INSERT_ID()",
            keyProperty = "like.likeId", before = false, resultType = Long.class)
    int insertLike(@Param("like") InterestDTO like);


    @DeleteProvider(type = LikeSqlProvider.class, method = "deleteLike")
    int deleteLike(@Param("likeId") Long likeId, @Param("userId") Long userId);

    @SelectProvider(type = LikeSqlProvider.class, method = "countByProject")
    int countByProject(@Param("projectId") Long projectId);
}
