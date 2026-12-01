package org.nurfet.tasktracker.repository.spec;

import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

public record TaskFilter(Boolean active, TaskStatus status, TaskPriority priority, String q) {
}
