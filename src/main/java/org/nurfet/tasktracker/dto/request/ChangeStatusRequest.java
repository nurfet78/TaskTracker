package org.nurfet.tasktracker.dto.request;

import jakarta.validation.constraints.NotNull;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

public record ChangeStatusRequest(

        @NotNull(message = "Укажите новый статус задачи")
        TaskStatus newStatus
) {
}
