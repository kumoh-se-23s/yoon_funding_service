package server.service;

import server.exception.DataAccessException;
import server.persistence.dao.AdminFundingStatusDAO;
import server.persistence.dto.AdminFundingStatusDTO;
import server.persistence.dto.UserDTO;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class AdminFundingStatusService {
    private final DataSource dataSource;
    private final AdminFundingStatusDAO adminFundingStatusDAO;

    public AdminFundingStatusService(DataSource dataSource,
                                     AdminFundingStatusDAO adminFundingStatusDAO) {
        this.dataSource = dataSource;
        this.adminFundingStatusDAO = adminFundingStatusDAO;
    }

    public List<AdminFundingStatusDTO> findAll(UserDTO loginUser, int sort) {
        if (loginUser == null || loginUser.getUserId() == null
                || !"admin".equals(loginUser.getRole())) {
            throw new SecurityException("관리자만 전체 프로젝트 펀딩 현황을 조회할 수 있습니다.");
        }

        try (Connection conn = dataSource.getConnection()) {
            return adminFundingStatusDAO.findAll(conn, sort);
        } catch (SQLException e) {
            throw new DataAccessException("관리자 전체 프로젝트 펀딩 현황 조회 실패", e);
        }
    }
}