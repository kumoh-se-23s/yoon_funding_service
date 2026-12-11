package server.service;


import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * 여러 DAO 호출을 같은 Connection에서 수행한다.
 * 등록·승인 도중 한 쿼리라도 실패하면 앞서 반영한 변경까지 취소한다.
 */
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
            throw new IllegalStateException("DB 조회 중 오류가 발생했습니다.", e);
        }
    }

    public <T> T write(Work<T> work) {
        try (Connection conn = dataSource.getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                // 비즈니스 예외도 insert 이후에 발생할 수 있다. 예외 유형과 관계없이 롤백한다.
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                if (e instanceof SQLException) {
                    throw new IllegalStateException("DB 저장 중 오류가 발생했습니다.", e);
                }
                throw e;
            } finally {
                // 커넥션 풀에 트랜잭션 상태가 남지 않도록 원래 설정을 복구한다.
                conn.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("DB 연결 또는 트랜잭션 정리에 실패했습니다.", e);
        }
    }
}
