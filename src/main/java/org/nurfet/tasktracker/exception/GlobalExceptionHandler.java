package org.nurfet.tasktracker.exception;

import jakarta.annotation.Nullable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
@RequiredArgsConstructor
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String ERROR_BASE_URI = "/error/";

    private final Clock clock;

    private record FieldValidationError(String field, String message, Object rejectedValue) {}

    private static String fieldPath(MismatchedInputException e) {
        return e.getPath().stream()
                .map(JacksonException.Reference::getPropertyName)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("."));
    }

    private static Object safeRejectedValue(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof String
        || value instanceof Number
        || value instanceof Boolean) {

            return value;
        }

        return value.toString();
    }

    private ProblemDetail buildProblem(HttpStatus status, String detail,
                                              String title, String errorType) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create(ERROR_BASE_URI + errorType));
        problem.setProperty("errorCode", errorType.toUpperCase(Locale.ROOT));
        problem.setProperty("timestamp", Instant.now(clock));

        return problem;
    }

    /**
     * Строит ответ в формате остальных ошибок валидации.
     * Текст исключения Jackson клиенту не отдаём: в нём есть имена внутренних классов.
     */
    private ResponseEntity<Object> badRequest(HttpHeaders headers, String field,
                                              String message, Object rejectedValue) {

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Одно или несколько правил валидации были нарушены",
                "Ошибка валидации",
                "validation_error");

        if (field != null && !field.isBlank()) {
            problem.setProperty("fieldErrors",
                    List.of(new FieldValidationError(field, message, safeRejectedValue(rejectedValue))));
        } else {
            problem.setDetail(message);
        }

        return ResponseEntity.badRequest().headers(headers).body(problem);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                            HttpHeaders headers,
                                                                            HttpStatusCode status,
                                                                            WebRequest request) {
        var fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(s -> new FieldValidationError(
                        s.getField(),
                        Objects.requireNonNullElse(s.getDefaultMessage(), "Invalid value"),
                        safeRejectedValue(s.getRejectedValue())
                )).toList();

        log.info("Validation failed. Errors: {}", fieldErrors.size());

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Одно или несколько правил валидации были нарушены",
                "Ошибка валидации",
                "validation_error");

        problem.setProperty("fieldErrors", fieldErrors);

        return ResponseEntity.badRequest().headers(headers).body(problem);
    }

    /**
     * Обрабатывает ошибки валидации параметров методов контроллера,
     * например @Size на @RequestParam.
     *
     * Возникает при нарушении ограничений Bean Validation
     * во время встроенной валидации Spring MVC.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        var fieldErrors = ex.getParameterValidationResults()
                .stream()
                .flatMap(result -> result.getResolvableErrors()
                        .stream()
                        .map(error -> new FieldValidationError(
                                result.getMethodParameter().getParameterName(),
                                Objects.requireNonNullElse(error.getDefaultMessage(), "Invalid value"),
                                null
                        )))
                .toList();

        log.info("Validation failed. Errors: {}", fieldErrors.size());

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Одно или несколько правил валидации были нарушены",
                "Ошибка валидации",
                "validation_error"
        );

        problem.setProperty("fieldErrors", fieldErrors);

        return ResponseEntity.badRequest().headers(headers).body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        Throwable cause = ex.getCause();

        // Недопустимое значение enum, например priority = "URGENT"
        if (cause instanceof InvalidFormatException ife
                && ife.getTargetType() != null
                && ife.getTargetType().isEnum()) {

            String field = fieldPath(ife);
            String allowed = Arrays.stream(ife.getTargetType().getEnumConstants())
                    .map(Object::toString)
                    .collect(Collectors.joining(", "));

            return badRequest(headers, field,
                    "Допустимые значения: " + allowed,
                    ife.getValue());
        }

        // Значение не того типа
        if (cause instanceof MismatchedInputException mie) {
            return badRequest(headers, fieldPath(mie), "Значение имеет неверный тип или формат", null);
        }

        // Пустое тело, синтаксическая ошибка JSON и прочее
        return badRequest(headers, null,
                "Тело запроса отсутствует или содержит некорректный JSON", null);
    }

    @ExceptionHandler(TaskNotFoundException.class)
    public ProblemDetail handleResourceNotFound(TaskNotFoundException ex) {
        log.info("Ресурс не найден {}", ex.getMessage());

        ProblemDetail problem = buildProblem(
                HttpStatus.NOT_FOUND,
                ex.getMessage(),
                "Ресурс не найден",
                "not_found"
        );

        problem.setProperty("taskId", ex.getTaskId());

        return problem;
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ProblemDetail handleInvalidStatus(InvalidStatusTransitionException ex) {
        log.info("Недопустимый переход статусов {}", ex.getMessage());

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                "Недопустимый переход статусов",
                "invalid_transition"
        );

        problem.setProperty("currentStatus", ex.getCurrentStatus());
        problem.setProperty("targetStatus", ex.getTargetStatus());

        return problem;
    }

    @ExceptionHandler(InvalidTaskStateException.class)
    public ProblemDetail handleInvalidTaskState(InvalidTaskStateException ex) {
        log.info("Ошибка удаления статуса {}", ex.getMessage());

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                "Ошибка удаления статуса",
                "error_deleting_status"
        );

        problem.setProperty("taskId", ex.getTaskId());
        problem.setProperty("currentStatus", ex.getCurrentStatus());

        return problem;
    }

    @ExceptionHandler(TaskNotEditableException.class)
    public ProblemDetail handleTaskNotEditable(TaskNotEditableException ex) {
        log.info("Ошибка редактирования задачи: {}", ex.getMessage());

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                "Ошибка редактирования задачи",
                "task_not_editable"
        );

        problem.setProperty("taskId", ex.getTaskId());
        problem.setProperty("currentStatus", ex.getCurrentStatus());

        return problem;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        log.warn("Неудачная попытка входа");

        return buildProblem(
                HttpStatus.UNAUTHORIZED,
                ex.getMessage(),
                "Ошибка авторизации",
                "invalid_credentials"
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        log.info("Недопустимые параметры запроса {}", ex.getMessage());

        return buildProblem(
                HttpStatus.BAD_REQUEST,
                ex.getMessage(),
                "Недопустимые параметры запроса",
                "invalid_request"
        );
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGenericException(Exception ex) {
        log.error("Непредвиденная ошибка", ex);

        return buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Произошла непредвиденная ошибка. Пожалуйста повторите попытку позже",
                "Непредвиденная ошибка",
                "internal_error"
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        String constraint = (ex.getCause() instanceof org.hibernate.exception.ConstraintViolationException cve)
                ? cve.getConstraintName()
                : null;

        log.warn("Нарушение целостности данных: constraint={}, cause={}",
                constraint, ex.getMostSpecificCause().getClass().getSimpleName());

        return buildProblem(
                HttpStatus.CONFLICT,
                "Операция нарушает ограничения целостности данных",
                "Нарушение целостности данных",
                "data_integrity"
        );
    }

    @ExceptionHandler(DomainException.class)
    public ProblemDetail handleDomainException(DomainException ex) {
        log.warn("Нарушено бизнес-правило: {}", ex.getMessage());

        return buildProblem(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                "Нарушено бизнес-правило",
                "business_rule"
        );
    }
}
