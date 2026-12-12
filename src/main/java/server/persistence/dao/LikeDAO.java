package server.persistence.dao;

import org.apache.ibatis.session.SqlSession;
import server.persistence.dto.InterestDTO;
import server.persistence.mapper.LikeMapper;

/**
 * 좋아요(interest 테이블) DAO
 * (기존 InterestDAO 는 사전 데이터 입력용 JDBC 코드라 그대로 두고, 좋아요 기능은 이 클래스로 처리한다)
 */
public class LikeDAO {

    private LikeMapper mapper(SqlSession session) {
        return session.getMapper(LikeMapper.class);
    }

    // 서포터 행 잠금.
    public boolean lockUser(SqlSession session, Long userId) {
        return mapper(session).lockUser(userId) != null;
    }

    public InterestDTO findLikeForUpdate(SqlSession session, Long userId, Long projectId) {
        return mapper(session).findLikeForUpdate(userId, projectId);
    }

    public InterestDTO findLike(SqlSession session, Long userId, Long projectId) {
        return mapper(session).findLike(userId, projectId);
    }

    public Long insertLike(SqlSession session, InterestDTO like) {
        return mapper(session).insertLike(like) == 1 ? like.getLikeId() : null;
    }

    public Long deleteLike(SqlSession session, Long likeId, Long userId) {
        return mapper(session).deleteLike(likeId, userId) == 1 ? likeId : null;
    }

    public int countByProject(SqlSession session, Long projectId) {
        return mapper(session).countByProject(projectId);
    }
}
