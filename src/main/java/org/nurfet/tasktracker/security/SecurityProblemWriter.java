package org.nurfet.tasktracker.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Формирует ответы об ошибках безопасности (401/403) в том же формате ProblemDetail,
 * что и {@code GlobalExceptionHandler}:
 * {@code type}, {@code title}, {@code status}, {@code detail}, {@code errorCode}, {@code timestamp}.
 *
 * <p>Используется из фильтров Spring Security, которые выполняются до контроллеров
 * и не попадают в {@code @RestControllerAdvice}.
 */
@Component
public class SecurityProblemWriter {

    private static final String ERROR_BASE_URI = "/error/";

    private final ObjectMapper objectMapper;
    private final Clock clock;

    public SecurityProblemWriter(ObjectMapper objectMapper, Clock clock) {
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void write(HttpServletResponse response,
                      HttpStatus status,
                      String title,
                      String detail,
                      String errorCode) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", ERROR_BASE_URI + errorCode);
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("errorCode", errorCode.toUpperCase(Locale.ROOT));
        body.put("timestamp", Instant.now(clock));

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(body));
        response.getWriter().flush();
    }
}
