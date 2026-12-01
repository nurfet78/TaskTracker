package org.nurfet.tasktracker.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

public record ChangeStatusRequest(

        @NotNull(message = "Укажите новый статус задачи")
        TaskStatus newStatus,

        @Size(max = 500, message = "Комментарий не должен превышать 500 символов")
        String comment
) {
}
