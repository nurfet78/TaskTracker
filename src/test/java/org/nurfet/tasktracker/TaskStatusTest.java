package org.nurfet.tasktracker;

import org.junit.jupiter.api.Test;
import org.nurfet.tasktracker.domain.enums.TaskStatus;

import static org.junit.jupiter.api.Assertions.*;

public class TaskStatusTest {

    @Test
    void canTransitionTo_returnsTrueForAllowedTransitions() {
        assertAll(
                () -> assertTrue(TaskStatus.NEW.canTransitionTo(TaskStatus.IN_PROGRESS)),
                () -> assertTrue(TaskStatus.NEW.canTransitionTo(TaskStatus.CANCELLED)),
                () -> assertTrue(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.DONE)),
                () -> assertTrue(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.CANCELLED))
        );
    }

    @Test
    void canTransitionTo_returnsFalseForForbiddenTransitions() {
        assertAll(
                () -> assertFalse(TaskStatus.NEW.canTransitionTo(TaskStatus.DONE)),
                () -> assertFalse(TaskStatus.IN_PROGRESS.canTransitionTo(TaskStatus.NEW)),
                () -> assertFalse(TaskStatus.DONE.canTransitionTo(TaskStatus.IN_PROGRESS)),
                () -> assertFalse(TaskStatus.CANCELLED.canTransitionTo(TaskStatus.NEW))
        );
    }

    @Test
    void canTransitionTo_returnsFalseForSameStatus() {
        for (TaskStatus status : TaskStatus.values()) {
            assertFalse(status.canTransitionTo(status));
        }
    }

    @Test
    void isActive_returnsTrueOnlyForNewAndInProgress() {
        assertAll(
                () -> assertTrue(TaskStatus.NEW.isActive()),
                () -> assertTrue(TaskStatus.IN_PROGRESS.isActive()),
                () -> assertFalse(TaskStatus.DONE.isActive()),
                () -> assertFalse(TaskStatus.CANCELLED.isActive())
        );
    }

    @Test
    void isTerminal_returnsTrueOnlyForDoneAndCancelled() {
        assertAll(
                () -> assertFalse(TaskStatus.NEW.isTerminal()),
                () -> assertFalse(TaskStatus.IN_PROGRESS.isTerminal()),
                () -> assertTrue(TaskStatus.DONE.isTerminal()),
                () -> assertTrue(TaskStatus.CANCELLED.isTerminal())
        );
    }

    @Test
    void isDeletable_returnsTrueOnlyForNewAndCancelled() {
        assertAll(
                () -> assertTrue(TaskStatus.NEW.isDeletable()),
                () -> assertFalse(TaskStatus.IN_PROGRESS.isDeletable()),
                () -> assertFalse(TaskStatus.DONE.isDeletable()),
                () -> assertTrue(TaskStatus.CANCELLED.isDeletable())
        );
    }
}
