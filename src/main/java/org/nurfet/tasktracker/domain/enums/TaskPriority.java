package org.nurfet.tasktracker.domain.enums;

import lombok.Getter;

@Getter
public enum TaskPriority {
    LOW(1),
    MEDIUM(2),
    HIGH(3),
    CRITICAL(4);

    private final int weight;

    TaskPriority(int weight) {
        this.weight = weight;
    }
}
