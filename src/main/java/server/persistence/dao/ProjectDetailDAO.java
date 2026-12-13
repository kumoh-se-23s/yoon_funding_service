package server.persistence.dao;

import org.apache.ibatis.session.SqlSession;
import server.persistence.dto.ProjectDetailDTO;
import server.persistence.dto.ProjectImageDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.RewardStockDTO;
import server.persistence.mapper.ProjectDetailMapper;

import java.util.List;

/**
 * 프로젝트 상세보기 DAO
 * (기존 ProjectDAO 는 다른 팀원 담당이라 건드리지 않고, 상세보기 조회는 이 클래스로 처리한다)
 */
public class ProjectDetailDAO {

    private ProjectDetailMapper mapper(SqlSession session) {
        return session.getMapper(ProjectDetailMapper.class);
    }

    public ProjectDetailDTO findProjectDetail(SqlSession session, Long projectId) {
        return mapper(session).findProjectDetail(projectId);
    }

    // 리워드 목록 + 신청 개수 (가격 낮은 순)
    public List<RewardStockDTO> findRewardsWithStock(SqlSession session, Long projectId) {
        return mapper(session).findRewardsWithStock(projectId);
    }

    public ProjectDetailDTO findImageAccess(SqlSession session, long projectId) {
        return mapper(session).findImageAccess(projectId);
    }

    public RewardDTO findRewardImage(SqlSession session, long projectId, long rewardId) {
        return mapper(session).findRewardImage(projectId, rewardId);
    }

    public ProjectImageDTO findProjectImage(SqlSession session, long projectId) {
        return mapper(session).findProjectImage(projectId);
    }
}
