package org.nurfet.tasktracker.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.nurfet.tasktracker.domain.enums.TaskPriority;

import java.util.Objects;

public record CreateTaskRequest(

        @NotBlank(message = "Укажите название задачи")
        @Size(max = 200, message = "Название задачи не должно превышать 200 символов")
        String title,

        @Size(max = 2000, message = "Описание задачи не должно превышать 2000 символов")
        String description,

        TaskPriority priority
) {
        public CreateTaskRequest {
                priority = Objects.requireNonNullElse(priority, TaskPriority.MEDIUM);
        }
}
