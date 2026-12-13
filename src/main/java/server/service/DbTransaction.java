package server.service;

import server.exception.DataAccessException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/** 한 작업의 DAO들이 같은 연결을 사용한다. 업무 예외는 원래 타입으로 호출자에게 전달한다. */
public class DbTransaction {
    @FunctionalInterface
    public interface Work<T> {
        T execute(Connection conn) throws SQLException;
    }

    private final DataSource dataSource;

    public DbTransaction(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> T read(Work<T> work) {
        try (Connection conn = dataSource.getConnection()) {
            return work.execute(conn);
        } catch (SQLException e) {
            throw new DataAccessException("DB 조회 중 오류가 발생했습니다.", e);
        }
    }

    public <T> T write(Work<T> work) {
        try (Connection conn = dataSource.getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            T result;
            try {
                result = work.execute(conn);
                conn.commit();
            } catch (SQLException | RuntimeException | Error failure) {
                try {
                    conn.rollback();
                    // rollback이 실패한 연결에서 autoCommit을 켜면 미완료 작업이 커밋될 수 있다.
                    conn.setAutoCommit(autoCommit);
                } catch (SQLException cleanupError) {
                    failure.addSuppressed(cleanupError);
                }
                throw failure;
            }
            conn.setAutoCommit(autoCommit);
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("DB 저장 또는 연결 처리 중 오류가 발생했습니다.", e);
        }
    }

    /** INSERT가 성공해도 생성된 키가 없으면 작업 전체를 취소한다. */
    static Long requireGeneratedId(Long id) throws SQLException {
        if (id == null || id <= 0) {
            throw new SQLException("저장 후 생성된 ID를 확인할 수 없습니다.");
        }
        return id;
    }
}
