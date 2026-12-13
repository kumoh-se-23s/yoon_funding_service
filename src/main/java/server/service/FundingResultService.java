package server.service;

import server.exception.DataAccessException;
import server.persistence.dao.FundingResultDAO;
import server.persistence.dto.ProjectDTO;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class FundingResultService {
    public enum DeliveryStatus {
        NOT_APPLICABLE("배송 대상 아님"),
        WAITING("배송 대기"),
        SHIPPING("배송 중"),
        DELIVERED("배송 완료");

        private final String displayName;

        DeliveryStatus(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final DataSource dataSource;
    private final FundingResultDAO fundingResultDAO;

    public FundingResultService(DataSource dataSource, FundingResultDAO fundingResultDAO) {
        this.dataSource = dataSource;
        this.fundingResultDAO = fundingResultDAO;
    }

    public int startReadyProjects() {
        try (Connection conn = dataSource.getConnection()) {
            return fundingResultDAO.startReadyProjects(conn);
        } catch (SQLException e) {
            throw new DataAccessException("예약 프로젝트 시작 처리 실패", e);
        }
    }

    public int finalizeEndedProjects() {
        try (Connection conn = dataSource.getConnection()) {
            return fundingResultDAO.finalizeEndedProjects(conn);
        } catch (SQLException e) {
            throw new DataAccessException("펀딩 종료 결과 처리 실패", e);
        }
    }

    public DeliveryStatus getDeliveryStatus(ProjectDTO project, LocalDateTime now,
                                            Duration deliveryDuration) {
        if (deliveryDuration.isZero() || deliveryDuration.isNegative()) {
            throw new IllegalArgumentException("배송 소요 시간은 0보다 커야 합니다.");
        }

        if (!"success".equals(project.getProgressStatus())) {
            return DeliveryStatus.NOT_APPLICABLE;
        }

        LocalDateTime startAt = project.getDeliveryStartAt();
        if (startAt == null || now.isBefore(startAt)) {
            return DeliveryStatus.WAITING;
        }

        Duration elapsed = Duration.between(startAt, now);
        if (elapsed.compareTo(deliveryDuration) < 0) {
            return DeliveryStatus.SHIPPING;
        }
        return DeliveryStatus.DELIVERED;
    }

    public ScheduledExecutorService startAutomaticFinalization(long intervalSeconds) {
        if (intervalSeconds <= 0) {
            throw new IllegalArgumentException("마감 확인 주기는 0초보다 커야 합니다.");
        }

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                finalizeEndedProjects();
            } catch (DataAccessException e) {
                System.err.println(e.getMessage());
            }
            try {
                startReadyProjects();
            } catch (DataAccessException e) {
                System.err.println(e.getMessage());
            }
        }, 0, intervalSeconds, TimeUnit.SECONDS);

        return scheduler;
    }
}
