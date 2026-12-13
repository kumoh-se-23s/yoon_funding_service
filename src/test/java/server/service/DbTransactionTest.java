package server.service;

import server.exception.BusinessException;
import server.exception.DataAccessException;
import server.exception.ErrorCode;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Test;
import server.persistence.dao.ProjectApprovalDAO;
import server.persistence.dao.ProjectDAO;
import server.persistence.dao.RewardDAO;
import server.persistence.dto.ProjectDTO;
import server.persistence.dto.RewardDTO;
import server.persistence.dto.UserDTO;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** DB 서버 없이 commit, rollback, 연결 복구와 예외 전달 순서를 검사한다. */
class DbTransactionTest {
    private final List<String> calls = new ArrayList<>();
    private final SQLException sqlError = new SQLException("SQL 실행 실패");
    private SQLException commitFailure;
    private SQLException rollbackFailure;
    private final BasicDataSource source = new BasicDataSource() {
        @Override
        public Connection getConnection() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "getAutoCommit" -> { return true; }
                            case "setAutoCommit" -> calls.add("auto=" + args[0]);
                            case "rollback" -> {
                                calls.add("rollback");
                                if (rollbackFailure != null) throw rollbackFailure;
                            }
                            case "commit" -> {
                                calls.add("commit");
                                if (commitFailure != null) throw commitFailure;
                            }
                            case "close" -> calls.add("close");
                            case "prepareStatement" -> throw sqlError;
                            default -> throw new AssertionError(method.getName());
                        }
                        return null;
                    });
        }
    };
    private final DbTransaction tx = new DbTransaction(source);

    @Test
    void 성공하면_커밋하고_설정을_복구한다() {
        assertEquals("ok", tx.write(conn -> "ok"));
        assertEquals(List.of("auto=false", "commit", "auto=true", "close"), calls);
    }

    @Test
    void 업무_거절은_롤백하고_같은_예외를_전달한다() {
        BusinessException refusal = new BusinessException(ErrorCode.REWARD_REQUIRED);
        assertSame(refusal, assertThrows(BusinessException.class,
                () -> tx.write(conn -> { throw refusal; })));
        assertEquals(List.of("auto=false", "rollback", "auto=true", "close"), calls);
    }

    @Test
    void 저장_SQL_실패시_롤백하고_원인을_보존한다() {
        DataAccessException failure = assertThrows(DataAccessException.class,
                () -> tx.write(conn -> { throw sqlError; }));
        assertSame(sqlError, failure.getCause());
        assertEquals(List.of("auto=false", "rollback", "auto=true", "close"), calls);
    }

    private final UserDTO maker = UserDTO.builder().role("maker").userId(7L).build();

    private RewardManagementService rewardService(RewardDAO rewards) {
        ProjectDAO projects = new ProjectDAO() {
            @Override
            public ProjectDTO findById(Connection conn, Long projectId) {
                return ProjectDTO.builder().projectId(projectId).userId(maker.getUserId()).build();
            }
        };
        return new RewardManagementService(source, projects, rewards, new ProjectApprovalDAO());
    }

    @Test
    void 기존_DAO가_감싼_SQL_오류를_서비스에서_구분하고_원인을_보존한다() {
        var service = rewardService(new RewardDAO());
        DataAccessException failure = assertThrows(DataAccessException.class,
                () -> service.listRewards(maker, 1L));
        assertSame(sqlError, failure.getCause());
        assertEquals(List.of("close"), calls);
    }

    @Test
    void 리워드_조회_중_SQL과_무관한_오류는_그대로_전달한다() {
        var failure = new IllegalStateException("SQL과 무관한 오류");
        var service = rewardService(new RewardDAO() {
            @Override
            public List<RewardDTO> findAll(Connection conn, Long projectId) {
                throw failure;
            }
        });
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.listRewards(maker, 1L)));
        assertEquals(List.of("close"), calls);
    }

    @Test
    void 생성된_ID가_없으면_등록을_취소한다() {
        DataAccessException failure = assertThrows(DataAccessException.class,
                () -> tx.write(conn -> DbTransaction.requireGeneratedId(null)));
        assertInstanceOf(SQLException.class, failure.getCause());
        assertEquals(List.of("auto=false", "rollback", "auto=true", "close"), calls);
    }

    @Test
    void 커밋이_실패하면_롤백하고_성공을_반환하지_않는다() {
        commitFailure = new SQLException("커밋 실패");
        DataAccessException failure = assertThrows(DataAccessException.class,
                () -> tx.write(conn -> "ok"));
        assertSame(commitFailure, failure.getCause());
        assertEquals(List.of("auto=false", "commit", "rollback", "auto=true", "close"), calls);
    }

    @Test
    void 롤백까지_실패하면_원래_원인을_보존하고_자동커밋을_켜지_않는다() {
        rollbackFailure = new SQLException("롤백 실패");
        DataAccessException failure = assertThrows(DataAccessException.class,
                () -> tx.write(conn -> { throw sqlError; }));
        assertSame(sqlError, failure.getCause());
        assertArrayEquals(new Throwable[]{rollbackFailure}, sqlError.getSuppressed());
        assertEquals(List.of("auto=false", "rollback", "close"), calls);
    }
}
