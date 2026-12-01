package org.nurfet.tasktracker;

import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.nurfet.tasktracker.domain.enums.TaskStatus;
import org.nurfet.tasktracker.dto.request.ChangeStatusRequest;
import org.nurfet.tasktracker.dto.request.CreateTaskRequest;
import org.nurfet.tasktracker.dto.request.UpdateTaskRequest;
import org.nurfet.tasktracker.exception.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

class GlobalExceptionHandlerTest {

    private static final Instant NOW = Instant.parse("2025-01-15T10:00:00Z");
    private static final String VALIDATION_DETAIL = "Одно или несколько правил валидации были нарушены";
    private static final String BAD_BODY_DETAIL = "Тело запроса отсутствует или содержит некорректный JSON";

    private static final TaskNotFoundException NOT_FOUND = TaskNotFoundException.task(42L);
    private static final InvalidStatusTransitionException CONFLICT =
            InvalidStatusTransitionException.of(TaskStatus.DONE, TaskStatus.NEW);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler(clock))
                .build();
    }

    // ------------------------------------------------------------------
    // MethodArgumentNotValidException
    // ------------------------------------------------------------------
    @Nested
    @DisplayName("Ошибки Bean Validation (@Valid)")
    class BeanValidation {

        @Test
        @DisplayName("CreateTaskRequest: пустой title и слишком длинное description -> два fieldErrors")
        void createReturnsFieldErrors() throws Exception {
            String tooLongDescription = "a".repeat(2001);

            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "  ", "description": "%s"}
                                    """.formatted(tooLongDescription)))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").value("Ошибка валидации"))
                    .andExpect(jsonPath("$.detail").value(VALIDATION_DETAIL))
                    .andExpect(jsonPath("$.type").value("/error/validation_error"))
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.timestamp").value(startsWith("2025-01-15T10:00:00")))
                    .andExpect(jsonPath("$.fieldErrors", hasSize(2)))
                    .andExpect(jsonPath("$.fieldErrors[?(@.field=='title')].message")
                            .value("Укажите название задачи"))
                    .andExpect(jsonPath("$.fieldErrors[?(@.field=='title')].rejectedValue")
                            .value("  "))
                    .andExpect(jsonPath("$.fieldErrors[?(@.field=='description')].message")
                            .value("Описание задачи не должно превышать 2000 символов"));
        }

        @Test
        @DisplayName("CreateTaskRequest: title длиннее 200 символов")
        void createTitleTooLong() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "%s"}
                                    """.formatted("a".repeat(201))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                    .andExpect(jsonPath("$.fieldErrors[0].message")
                            .value("Название задачи не должно превышать 200 символов"));
        }

        @Test
        @DisplayName("Отсутствующий title -> rejectedValue = null")
        void nullRejectedValue() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"description": "text"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                    .andExpect(jsonPath("$.fieldErrors[0].message").value("Укажите название задачи"))
                    .andExpect(jsonPath("$.fieldErrors[0].rejectedValue").value(nullValue()));
        }

        @Test
        @DisplayName("UpdateTaskRequest: свои тексты ошибок")
        void updateReturnsFieldErrors() throws Exception {
            mockMvc.perform(put("/test/tasks/1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {
                                "title": "",
                                "description": "Описание задачи",
                                "priority": "MEDIUM"
                            }
                            """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                    .andExpect(jsonPath("$.fieldErrors[0].message")
                            .value("Название задачи не должно быть пустым"))
                    .andExpect(jsonPath("$.fieldErrors[0].rejectedValue").value(""));
        }

        @Test
        @DisplayName("ChangeStatusRequest: пустой статус при обновлении")
        void changeStatusFieldError() throws Exception {

            mockMvc.perform(patch("/test/tasks/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                            {
                                "newStatus": null,
                                "comment": "Смена статуса"
                            }
                            """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("newStatus"))
                    .andExpect(jsonPath("$.fieldErrors[0].message")
                            .value("Укажите новый статус задачи"))
                    .andExpect(jsonPath("$.fieldErrors[0].rejectedValue").value(nullValue()));
        }

        @Test
        @DisplayName("Валидное тело без description — обработчик не вмешивается")
        void validBody() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "Новая задача"}
                                    """))
                    .andExpect(status().isOk());
        }
    }

    // ------------------------------------------------------------------
    // HttpMessageNotReadableException
    // ------------------------------------------------------------------
    @Nested
    @DisplayName("Нечитаемое тело запроса")
    class NotReadable {

        @Test
        @DisplayName("Недопустимое значение newStatus -> список допустимых значений")
        void invalidEnum() throws Exception {
            mockMvc.perform(patch("/test/tasks/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"newStatus": "UNKNOWN"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("/error/validation_error"))
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.detail").value(VALIDATION_DETAIL))
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("newStatus"))
                    .andExpect(jsonPath("$.fieldErrors[0].message")
                            .value("Допустимые значения: NEW, IN_PROGRESS, DONE, CANCELLED"))
                    .andExpect(jsonPath("$.fieldErrors[0].rejectedValue").value("UNKNOWN"));
        }

        @Test
        @DisplayName("Допустимый newStatus — обработчик не вмешивается")
        void validEnum() throws Exception {
            mockMvc.perform(patch("/test/tasks/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"newStatus": "IN_PROGRESS", "comment": "берём в работу"}
                                    """))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Объект вместо строки в title -> сообщение о неверном типе, rejectedValue = null")
        void wrongType() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": {"a": 1}}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(VALIDATION_DETAIL))
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                    .andExpect(jsonPath("$.fieldErrors[0].message")
                            .value("Значение имеет неверный тип или формат"))
                    .andExpect(jsonPath("$.fieldErrors[0].rejectedValue").value(nullValue()));
        }

        @Test
        @DisplayName("Синтаксически некорректный JSON -> общий detail без fieldErrors")
        void malformedJson() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{ not-a-json"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Ошибка валидации"))
                    .andExpect(jsonPath("$.detail").value(BAD_BODY_DETAIL))
                    .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        }

        @Test
        @DisplayName("Пустое тело -> общий detail без fieldErrors")
        void emptyBody() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(BAD_BODY_DETAIL))
                    .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        }

        @Test
        @DisplayName("Текст исключения Jackson и имена классов не утекают клиенту")
        void doesNotLeakInternals() throws Exception {
            mockMvc.perform(post("/test/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": {"a": 1}}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(not(containsString("com.fasterxml"))))
                    .andExpect(content().string(not(containsString("tools.jackson"))))
                    .andExpect(content().string(not(containsString("java.lang.String"))))
                    .andExpect(content().string(not(containsString(CreateTaskRequest.class.getName()))));
        }

        @Test
        @DisplayName("Ошибка enum не раскрывает имя класса TaskStatus")
        void enumErrorDoesNotLeakClassName() throws Exception {
            mockMvc.perform(patch("/test/tasks/1/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"newStatus": "UNKNOWN"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(not(containsString("com.fasterxml"))))
                    .andExpect(content().string(not(containsString("tools.jackson"))))
                    .andExpect(content().string(not(containsString(TaskStatus.class.getName()))));
        }
    }

    // ------------------------------------------------------------------
    // Доменные исключения
    // ------------------------------------------------------------------
    @Nested
    @DisplayName("Доменные исключения")
    class DomainExceptions {

        @Test
        @DisplayName("TaskNotFoundException -> 404 + taskId")
        void taskNotFound() throws Exception {
            mockMvc.perform(get("/test/tasks/not-found"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.title").value("Ресурс не найден"))
                    .andExpect(jsonPath("$.detail").value("Задача с идентификатором 42 не найдена"))
                    .andExpect(jsonPath("$.type").value("/error/not_found"))
                    .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"))
                    .andExpect(jsonPath("$.timestamp").value(startsWith("2025-01-15T10:00:00")))
                    .andExpect(jsonPath("$.taskId").value(42));
        }

        @Test
        @DisplayName("InvalidStatusTransitionException -> 409 + currentStatus/targetStatus")
        void invalidTransition() throws Exception {
            mockMvc.perform(get("/test/tasks/conflict"))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.title").value("Недопустимый переход статусов"))
                    .andExpect(jsonPath("$.detail").value("Недопустимый переход статуса DONE в статус NEW"))
                    .andExpect(jsonPath("$.type").value("/error/invalid_transition"))
                    .andExpect(jsonPath("$.errorCode").value("INVALID_TRANSITION"))
                    .andExpect(jsonPath("$.timestamp").value(startsWith("2025-01-15T10:00:00")))
                    .andExpect(jsonPath("$.currentStatus").value("DONE"))
                    .andExpect(jsonPath("$.targetStatus").value("NEW"));
        }

        @Test
        @DisplayName("TaskNotEditableException -> 409 + taskId/currentStatus")
        void taskNotEditable() throws Exception {
            mockMvc.perform(put("/test/tasks/42/not-editable")
                            .param("status", "DONE"))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.title").value("Ошибка редактирования задачи"))
                    .andExpect(jsonPath("$.detail").value("Задачу с id=42 нельзя редактировать в статусе DONE"))
                    .andExpect(jsonPath("$.type").value("/error/task_not_editable"))
                    .andExpect(jsonPath("$.taskId").value(42))
                    .andExpect(jsonPath("$.currentStatus").value("DONE"));
        }

        @ParameterizedTest
        @EnumSource(value = TaskStatus.class, names = {"IN_PROGRESS"})
        @DisplayName("Удаление задачи в недопустимом статусе -> 409")
        void cannotDeleteTask(TaskStatus taskStatus) throws Exception {

            mockMvc.perform(delete("/test/tasks/42")
                            .param("status", taskStatus.name()))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.taskId").value(42L))
                    .andExpect(jsonPath("$.currentStatus").value(taskStatus.name()))
                    .andExpect(jsonPath("$.detail").value(
                            "Задачу с id=42 нельзя удалить в статусе %s".formatted(taskStatus)
                    ));
        }
    }

    // ------------------------------------------------------------------
    // Тестовый контроллер (только для этих тестов)
    // ------------------------------------------------------------------

    @RestController
    @RequestMapping("/test/tasks")
    static class TestController {

        @PostMapping
        void create(@Valid @RequestBody CreateTaskRequest body) {
        }

        @PutMapping("/{id}")
        void update(@PathVariable Long id, @Valid @RequestBody UpdateTaskRequest body) {
        }

        @PutMapping("/{id}/not-editable")
        void notEditable(@PathVariable Long id, @RequestParam TaskStatus status) {
            throw TaskNotEditableException.cannotEdit(id, status);
        }

        @PatchMapping("/{id}/status")
        void changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest body) {
        }

        @GetMapping("/not-found")
        void notFound() {
            throw NOT_FOUND;
        }

        @GetMapping("/conflict")
        void conflict() {
            throw CONFLICT;
        }

        @DeleteMapping("/{id}")
        void delete(@PathVariable Long id, @RequestParam TaskStatus status) {
            throw InvalidTaskStateException.cannotDelete(id, status);
        }
    }
}
