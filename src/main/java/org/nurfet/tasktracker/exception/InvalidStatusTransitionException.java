package org.nurfet.tasktracker.exception;

import lombok.Getter;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

@Getter
public class InvalidStatusTransitionException extends DomainException {

    private final TaskStatus currentStatus;
    private final TaskStatus targetStatus;

    private InvalidStatusTransitionException(TaskStatus currentStatus, TaskStatus targetStatus) {
        super("Недопустимый переход статуса %s в статус %s".formatted(currentStatus, targetStatus));
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public static InvalidStatusTransitionException of(TaskStatus currentStatus, TaskStatus targetStatus) {
        return new InvalidStatusTransitionException(currentStatus, targetStatus);
    }
}
