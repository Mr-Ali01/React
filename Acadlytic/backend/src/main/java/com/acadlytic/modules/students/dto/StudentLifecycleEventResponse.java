package com.acadlytic.modules.students.dto;

import java.time.Instant;

public record StudentLifecycleEventResponse(
        Long id,
        Long enrollmentId,
        String eventType,
        String fromValue,
        String toValue,
        String reason,
        Long actorUserId,
        Instant createdAt
) {
}
