package org.nurfet.tasktracker.domain.enums;

public enum TaskStatus {
    NEW,
    IN_PROGRESS,
    DONE,
    CANCELLED;

    public boolean canTransitionTo(TaskStatus target) {
        if (target == this) {
            return false;
        }

        return switch (this) {
            case NEW -> target == IN_PROGRESS || target == CANCELLED;
            case IN_PROGRESS -> target == DONE || target == CANCELLED;
            case DONE, CANCELLED -> false;
        };
    }

    public boolean isActive() {
        return this == NEW || this == IN_PROGRESS;
    }

    public boolean isTerminal() {
        return this == DONE || this == CANCELLED;
    }

    public boolean isDeletable() {
        return this != IN_PROGRESS;
    }

    public boolean isEditable() {
        return this == NEW || this == IN_PROGRESS;
    }
}
