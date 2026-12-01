package org.nurfet.tasktracker.exception;

import lombok.Getter;

@Getter
public class TaskNotFoundException extends DomainException {

    private final Long taskId;

    private TaskNotFoundException(Long taskId, String message) {
        super(message);

        this.taskId = taskId;
    }

    public static TaskNotFoundException task(Long id) {
        return new TaskNotFoundException(id,
                "Задача с идентификатором %d не найдена".formatted(id));
    }
}
