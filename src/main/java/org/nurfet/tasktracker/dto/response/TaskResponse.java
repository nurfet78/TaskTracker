package org.nurfet.tasktracker.dto.response;

import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

import java.time.Instant;

public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt
) {
}
