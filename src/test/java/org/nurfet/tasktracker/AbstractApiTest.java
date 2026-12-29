package org.nurfet.tasktracker;

import org.junit.jupiter.api.BeforeEach;
import org.nurfet.config.AbstractIntegrationTest;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient.ResponseSpec;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class AbstractApiTest extends AbstractIntegrationTest {

    protected static final String TASKS = "/api/v1/tasks";

    protected static final String AUTH_LOGIN = "/api/auth/login";
    protected static final String AUTH_ME = "/api/auth/me";
    protected static final String AUTH_LOGOUT = "/api/auth/logout";
    protected static final String AUTH_CSRF = "/api/auth/csrf";
    protected static final String CSRF_HEADER = "X-XSRF-TOKEN";

    protected static final String TEST_USERNAME = "admin";
    protected static final String TEST_PASSWORD = "admin";

    @Autowired
    private WebTestClient webTestClient;

    /** Неавторизованный клиент. */
    protected WebTestClient client;

    /** Сессия, с которой выполняются "обычные" запросы (get/post/put/patch/delete). */
    protected Session session;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        client = webTestClient.mutate()
                .responseTimeout(Duration.ofSeconds(30))
                .build();

        jdbc.execute("""
            truncate tasks
            restart identity cascade
            """);

        session = login(TEST_USERNAME, TEST_PASSWORD);
        assertEquals(200, session.status(), "Не удалось выполнить вход тестовым пользователем");
    }

    // ------------------------------------------------------------------
    // Вспомогательные методы для авторизации
    // ------------------------------------------------------------------

    /** Состояние CSRF-сессии: cookie сессии и CSRF-токен. */
    protected record CsrfState(String cookieName, String cookieValue, String token) {
    }

    /** Авторизованная сессия: cookie сессии и CSRF-токен для заголовка X-XSRF-TOKEN. */
    protected record Session(String cookieName, String cookieValue, String csrfToken, int status) {
    }

    /**
     * Выполняет полный SPA-сценарий входа: GET /api/auth/csrf -> POST /api/auth/login ->
     * GET /api/auth/csrf (токен после входа ротируется).
     *
     * @param existingCookie cookie существующей сессии (может быть null)
     */
    protected Session login(String username, String password, ResponseCookie existingCookie) {
        CsrfState csrf = fetchCsrf(
                existingCookie == null ? null : existingCookie.getName(),
                existingCookie == null ? null : existingCookie.getValue()
        );

        assertTrue(
                csrf.cookieName() != null && !csrf.cookieName().isBlank(),
                "Имя session cookie не должно быть пустым"
        );
        assertTrue(
                csrf.cookieValue() != null && !csrf.cookieValue().isBlank(),
                "Значение session cookie не должно быть пустым"
        );

        EntityExchangeResult<Map<String, Object>> result = client.post()
                .uri(AUTH_LOGIN)
                .cookie(csrf.cookieName(), csrf.cookieValue())
                .header(CSRF_HEADER, csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("username", username, "password", password))
                .exchange()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult();

        int status = result.getStatus().value();

        if (status != 200) {
            return new Session(
                    csrf.cookieName(),
                    csrf.cookieValue(),
                    csrf.token(),
                    status
            );
        }

        // После успешного входа Spring Security может изменить идентификатор сессии.
        ResponseCookie updatedCookie = result.getResponseCookies().getFirst("JSESSIONID");

        String cookieName = csrf.cookieName();
        String cookieValue = csrf.cookieValue();

        if (updatedCookie != null && !updatedCookie.getValue().isBlank()) {
            cookieName = updatedCookie.getName();
            cookieValue = updatedCookie.getValue();
        }

        // Получаем новый CSRF-токен с обновлённой сессией.
        CsrfState newCsrf = fetchCsrf(cookieName, cookieValue);

        return new Session(
                newCsrf.cookieName(),
                newCsrf.cookieValue(),
                newCsrf.token(),
                status
        );
    }

    protected Session login(String username, String password) {
        return login(username, password, null);
    }

    protected CsrfState fetchCsrf(String cookieName, String cookieValue) {
        WebTestClient.RequestHeadersSpec<?> spec = client.get().uri(AUTH_CSRF);

        if (cookieName != null && !cookieName.isBlank()) {
            assertTrue(
                    cookieValue != null && !cookieValue.isBlank(),
                    "Значение session cookie не должно быть пустым"
            );

            spec = spec.cookie(cookieName, cookieValue);
        }

        EntityExchangeResult<Map<String, Object>> result = spec.exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult();

        // Если сервер выдал новую сессионную cookie, используем её.
        ResponseCookie sessionCookie = result.getResponseCookies().getFirst("JSESSIONID");

        if (sessionCookie != null && !sessionCookie.getValue().isBlank()) {
            cookieName = sessionCookie.getName();
            cookieValue = sessionCookie.getValue();
        }

        assertTrue(
                cookieName != null && !cookieName.isBlank(),
                "Не удалось получить имя session cookie JSESSIONID"
        );
        assertTrue(
                cookieValue != null && !cookieValue.isBlank(),
                "Не удалось получить значение session cookie JSESSIONID"
        );

        Map<String, Object> body = result.getResponseBody();

        assertNotNull(body, "Ответ /api/auth/csrf не должен быть пустым");

        Object token = body.get("token");

        assertTrue(
                token instanceof String && !((String) token).isBlank(),
                "Ответ /api/auth/csrf должен содержать непустой CSRF-токен"
        );

        return new CsrfState(cookieName, cookieValue, (String) token);
    }

    protected static ResponseCookie cookieNamed(EntityExchangeResult<?> result, String name) {
        return result.getResponseCookies().getFirst(name);
    }

    protected static String setCookieHeader(EntityExchangeResult<?> result) {
        return result.getResponseHeaders().getFirst("Set-Cookie");
    }

    protected static void assertSessionCookieIsHardened(ResponseCookie cookie) {
        assertNotNull(cookie, "Ожидалась cookie сессии");
        assertTrue(cookie.isHttpOnly(), "Cookie сессии должна быть HttpOnly");
        assertEquals("Lax", cookie.getSameSite(), "Cookie сессии должна иметь SameSite=Lax");
    }

    // ------------------------------------------------------------------
    // Запросы от имени авторизованного пользователя (с cookie и CSRF-токеном)
    // ------------------------------------------------------------------

    protected ResponseSpec get(String uri, Object... vars) {
        return client.get().uri(uri, vars)
                .cookie(session.cookieName(), session.cookieValue())
                .exchange();
    }

    protected ResponseSpec post(String uri, Object body, Object... vars) {
        return client.post().uri(uri, vars)
                .cookie(session.cookieName(), session.cookieValue())
                .header(CSRF_HEADER, session.csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec put(String uri, Object body, Object... vars) {
        return client.put().uri(uri, vars)
                .cookie(session.cookieName(), session.cookieValue())
                .header(CSRF_HEADER, session.csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec patch(String uri, Object body, Object... vars) {
        return client.patch().uri(uri, vars)
                .cookie(session.cookieName(), session.cookieValue())
                .header(CSRF_HEADER, session.csrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec delete(String uri, Object... vars) {
        return client.delete().uri(uri, vars)
                .cookie(session.cookieName(), session.cookieValue())
                .header(CSRF_HEADER, session.csrfToken())
                .exchange();
    }

    // ------------------------------------------------------------------
    // Запросы без авторизации (для проверки защиты API)
    // ------------------------------------------------------------------

    protected ResponseSpec anonGet(String uri, Object... vars) {
        return client.get().uri(uri, vars).exchange();
    }

    protected ResponseSpec anonPost(String uri, Object body, Object... vars) {
        return client.post().uri(uri, vars)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec anonPut(String uri, Object body, Object... vars) {
        return client.put().uri(uri, vars)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec anonPatch(String uri, Object body, Object... vars) {
        return client.patch().uri(uri, vars)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body).exchange();
    }

    protected ResponseSpec anonDelete(String uri, Object... vars) {
        return client.delete().uri(uri, vars).exchange();
    }

    // ------------------------------------------------------------------
    // Разбор ответов
    // ------------------------------------------------------------------

    protected Map<String, Object> bodyOf(ResponseSpec spec) {
        return spec.expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult().getResponseBody();
    }

    protected static long number(Map<String, Object> body, String field) {
        return ((Number)body.get(field)).longValue();
    }

    protected record ApiResult(int status, String type) {}

    protected ApiResult result(ResponseSpec spec) {
        var exchange = spec.expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult();
        Map<String, Object> body = exchange.getResponseBody();
        String type = body == null ? null : (String) body.get("type");

        return new ApiResult(exchange.getStatus().value(), type);
    }

    protected int status(ResponseSpec spec) {
        return spec.expectBody().returnResult().getStatus().value();
    }

    protected long createTask(
            String title,
            String description,
            TaskPriority priority
    ) {
        Map<String, Object> body = Map.of(
                "title", title,
                "description", description,
                "priority", priority
        );

        return number(
                bodyOf(post(TASKS, body)
                        .expectStatus().isCreated()),
                "id"
        );
    }

    protected long createTask(String title, String description) {
        return createTask(title, description, TaskPriority.MEDIUM);
    }
}
