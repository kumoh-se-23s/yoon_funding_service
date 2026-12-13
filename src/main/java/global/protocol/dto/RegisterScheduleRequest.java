package global.protocol.dto;

import java.time.LocalDateTime;

public record RegisterScheduleRequest(
        Long projectId, LocalDateTime paymentDueAt, LocalDateTime deliveryStartAt) { }
