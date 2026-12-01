package org.nurfet.tasktracker.dto.request;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.nurfet.tasktracker.domain.enums.TaskPriority;

public record UpdateTaskRequest(

        @NotBlank(message = "Название задачи не должно быть пустым")
        @Size(max = 200, message = "Название задачи не должно превышать 200 символов")
        String title,

        @Size(max = 2000, message = "Описание не должно превышать 2000 символов")
        String description,

        @NotNull(message = "Приоритет задачи не должен быть пустым")
        TaskPriority priority
) {
}
