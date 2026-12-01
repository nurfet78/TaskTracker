package org.nurfet.tasktracker.exception;

import lombok.Getter;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

@Getter
public class TaskNotEditableException extends DomainException {

    private final Long taskId;
    private final TaskStatus currentStatus;

    private TaskNotEditableException(String message, Long taskId, TaskStatus currentStatus) {
        super(message);
        this.taskId = taskId;
        this.currentStatus = currentStatus;
    }

    public static TaskNotEditableException cannotEdit(Long taskId, TaskStatus status) {
        return new TaskNotEditableException(
                "Задачу с id=%d нельзя редактировать в статусе %s".formatted(taskId, status),
                taskId,
                status
        );
    }
}
