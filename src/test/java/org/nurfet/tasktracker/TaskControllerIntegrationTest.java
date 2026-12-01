package org.nurfet.tasktracker;

import org.junit.jupiter.api.Test;
import org.nurfet.tasktracker.domain.enums.TaskPriority;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;


public class TaskControllerIntegrationTest extends AbstractApiTest {

    @Test
    void task_create_returns201_withStatusNew() {
        Map<String, Object> body = Map.of(
                "title", "Изучить Docker",
                "description", "Разобраться с Docker Compose",
                "priority", TaskPriority.HIGH
        );

        post(TASKS, body)
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNumber()
                .jsonPath("$.title").isEqualTo("Изучить Docker")
                .jsonPath("$.description").isEqualTo("Разобраться с Docker Compose")
                .jsonPath("$.status").isEqualTo("NEW")
                .jsonPath("$.priority").isEqualTo("HIGH");
    }

    @Test
    void task_create_blankTitle_returns400() {
        Map<String, Object> body = Map.of(
                "title", " ",
                "priority", TaskPriority.MEDIUM
        );

        post(TASKS, body)
                .expectStatus().isBadRequest();
    }

    @Test
    void task_getById_notFound_returns404() {
        get(TASKS + "/{id}", 999).expectStatus().isNotFound();
    }

    @Test
    void task_getAll_filtersByStatus() {
        Map<String, Object> body = Map.of(
                "title", "Реализовать REST API для задач"
        );

        createTask("Реализовать REST API для задач", "");

        get(TASKS + "?status=NEW")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(1)
                .jsonPath("$.content[0].title").isEqualTo("Реализовать REST API для задач");
    }

    @Test
    void task_getAll_filtersByActiveTrue() {
        createTask("Новая задача", "");

        long inProgressId = createTask("Задача в работе", "");
        patch(TASKS + "/{id}/status", Map.of("newStatus", "IN_PROGRESS"), inProgressId)
                .expectStatus().isOk();

        long doneId = createTask("Завершённая задача", "");
        patch(TASKS + "/{id}/status", Map.of("newStatus", "IN_PROGRESS"), doneId)
                .expectStatus().isOk();
        patch(TASKS + "/{id}/status", Map.of("newStatus", "DONE"), doneId)
                .expectStatus().isOk();

        get(TASKS + "?active=true")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(2)
                .jsonPath("$.content[*].status").<List<String>>value(statuses ->
                        assertThat(statuses).containsExactlyInAnyOrder("NEW", "IN_PROGRESS"));
    }

    @Test
    void task_getAll_filtersByActiveFalse() {
        createTask("Новая задача", "");

        long inProgressId = createTask("Задача в работе", "");
        patch(TASKS + "/{id}/status", Map.of("newStatus", "IN_PROGRESS"), inProgressId)
                .expectStatus().isOk();

        long doneId = createTask("Завершённая задача", "");
        patch(TASKS + "/{id}/status", Map.of("newStatus", "IN_PROGRESS"), doneId)
                .expectStatus().isOk();
        patch(TASKS + "/{id}/status", Map.of("newStatus", "DONE"), doneId)
                .expectStatus().isOk();

        long cancelledId = createTask("Отменённая задача", "");
        patch(TASKS + "/{id}/status", Map.of("newStatus", "CANCELLED"), cancelledId)
                .expectStatus().isOk();

        get(TASKS + "?active=false")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(2)
                .jsonPath("$.content[*].status").<List<String>>value(statuses ->
                        assertThat(statuses).containsExactlyInAnyOrder("DONE", "CANCELLED"));
    }

    @Test
    void task_update_returns200_withUpdatedFields() {
        long id = createTask("Старое название", "Старое описание");

        Map<String, Object> body = Map.of(
                "title", "Новое название",
                "description", "Новое описание",
                "priority", "HIGH"
        );

        put(TASKS + "/{id}", body, id)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id)
                .jsonPath("$.title").isEqualTo("Новое название")
                .jsonPath("$.description").isEqualTo("Новое описание")
                .jsonPath("$.priority").isEqualTo("HIGH")
                .jsonPath("$.status").isEqualTo("NEW");
    }

    @Test
    void task_delete_returns204() {
        long id = createTask("Удалить задачу", "");

        delete(TASKS + "/{id}", id)
                .expectStatus().isNoContent();

        get(TASKS + "/{id}", id)
                .expectStatus().isNotFound();
    }

    @Test
    void task_changeStatus_returns200_withUpdatedStatus() {
        long id = createTask("Изучить Spring MVC", "");

        patch(TASKS + "/{id}/status",
                Map.of("newStatus", "IN_PROGRESS"), id)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(id)
                .jsonPath("$.status").isEqualTo("IN_PROGRESS");
    }

    @Test
    void task_getAll_filtersByQueryInTitle() {
        createTask("Изучить Spring Boot", "");
        createTask("Изучить Docker", "");

        get(TASKS + "?q=Spring")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(1)
                .jsonPath("$.content[0].title").isEqualTo("Изучить Spring Boot");
    }

    @Test
    void task_getAll_filtersByPartialTitleMatch() {
        createTask("Изучить Spring Boot", "Разобраться с фреймворком");
        createTask("Изучить Docker", "Настроить контейнеры");

        get(TASKS + "?q=Spring")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(1)
                .jsonPath("$.content[0].title").isEqualTo("Изучить Spring Boot");
    }

    @Test
    void task_getAll_returnsEmptyPage_whenQueryDoesNotMatch() {
        createTask("Изучить Spring Boot", "");

        get(TASKS + "?q=Kafka")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(0)
                .jsonPath("$.content").isEmpty();
    }

    @Test
    void task_getAll_returns400_whenQueryExceedsMaxLength() {
        String query = "a".repeat(201);

        get(TASKS + "?q={q}", query)
                .expectStatus().isBadRequest();
    }
}
