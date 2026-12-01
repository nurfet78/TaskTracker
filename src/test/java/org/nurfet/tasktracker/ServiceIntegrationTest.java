package org.nurfet.tasktracker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.nurfet.config.AbstractIntegrationTest;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.nurfet.tasktracker.domain.enums.TaskStatus;
import org.nurfet.tasktracker.dto.request.ChangeStatusRequest;
import org.nurfet.tasktracker.dto.request.CreateTaskRequest;
import org.nurfet.tasktracker.dto.response.TaskResponse;
import org.nurfet.tasktracker.exception.InvalidTaskStateException;
import org.nurfet.tasktracker.service.TaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;

import static org.junit.jupiter.api.Assertions.*;

public class ServiceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    TaskService taskService;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("""
            truncate tasks
            restart identity cascade
            """);
    }

    private TaskResponse createTask(String title, String description, TaskPriority priority) {
        return taskService.create(new CreateTaskRequest(title, description, priority));
    }

    private TaskResponse changeStatus(Long taskId, TaskStatus status, String comment) {
        return taskService.changeStatus(taskId,
                new ChangeStatusRequest(status, comment));
    }

    @Test
    void createTask_persistsTaskWithDefaultValues() {
        TaskResponse task = createTask(
                "Изучить Spring Security",
                "Разобраться с JWT",
                TaskPriority.MEDIUM
        );

        String status = jdbc.queryForObject(
                "SELECT status FROM tasks WHERE id = ?",
                String.class,
                task.id()
        );

        String priority = jdbc.queryForObject(
                "SELECT priority FROM tasks WHERE id = ?",
                String.class,
                task.id()
        );

        assertEquals("NEW", status);
        assertEquals("MEDIUM", priority);
    }

    @Test
    void changeStatusToDone_setsCompletedAt() {
        TaskResponse task = createTask(
                "Изучить Docker",
                "Разобраться с Docker Compose",
                TaskPriority.CRITICAL
        );

        changeStatus(task.id(), TaskStatus.IN_PROGRESS, "Начал выполнение");
        changeStatus(task.id(), TaskStatus.DONE, "Выполнено");

        String status = jdbc.queryForObject(
                "SELECT status FROM tasks WHERE id = ?",
                String.class,
                task.id()
        );

        Timestamp completedAt = jdbc.queryForObject(
                "SELECT completed_at FROM tasks WHERE id = ?",
                Timestamp.class,
                task.id()
        );

        assertEquals("DONE", status);
        assertNotNull(completedAt);
    }

    @ParameterizedTest
    @EnumSource(value = TaskStatus.class, names = {"NEW", "DONE", "CANCELLED"})
    @DisplayName("Удаление задачи в допустимом статусе")
    void deleteTask_withDeletableStatus_deletesTask(TaskStatus status) {
        TaskResponse task = createTask(
                "Изучить Spring Security",
                "Разобраться с JWT",
                TaskPriority.MEDIUM
        );

        if (status == TaskStatus.DONE) {
            changeStatus(task.id(), TaskStatus.IN_PROGRESS, "Начал работу");
            changeStatus(task.id(), TaskStatus.DONE, "Завершил работу");
        } else if (status == TaskStatus.CANCELLED) {
            changeStatus(task.id(), TaskStatus.CANCELLED, "Отменил задачу");
        }

        taskService.delete(task.id());

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE id = ?",
                Integer.class,
                task.id()
        );

        assertEquals(0, count);
    }

    @Test
    @DisplayName("Удаление задачи в статусе IN_PROGRESS -> ошибка")
    void deleteTask_withInProgressStatus_throwsException() {
        TaskResponse task = createTask(
                "Изучить Spring Security",
                "Разобраться с JWT",
                TaskPriority.MEDIUM
        );

        changeStatus(task.id(), TaskStatus.IN_PROGRESS, "Начал работу");

        assertThrows(
                InvalidTaskStateException.class,
                () -> taskService.delete(task.id())
        );

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM tasks WHERE id = ?",
                Integer.class,
                task.id()
        );

        assertEquals(1, count);
    }
}
