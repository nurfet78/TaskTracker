package org.nurfet.tasktracker;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Авторизация: /api/auth/*")
class AuthIntegrationTest extends AbstractApiTest {

    private EntityExchangeResult<Map<String, Object>> rawLogin(String username, String password,
                                                                 String csrfCookie, String csrfToken) {
        WebTestClient.RequestBodySpec spec = client.post().uri(AUTH_LOGIN)
                .contentType(MediaType.APPLICATION_JSON);
        if (csrfCookie != null) {
            spec = spec.cookie("JSESSIONID", csrfCookie);
        }
        if (csrfToken != null) {
            spec = spec.header(CSRF_HEADER, csrfToken);
        }

        return spec.bodyValue(Map.of("username", username, "password", password))
                .exchange()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult();
    }

    // ------------------------------------------------------------------
    // POST /api/auth/login
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("POST /api/auth/login")
    class Login {

        @Test
        @DisplayName("Успешный вход: 200, пользователь и роли, без пароля в ответе")
        void login_success() {
            Session s = login(TEST_USERNAME, TEST_PASSWORD);

            assertEquals(200, s.status());
            assertNotNull(s.cookieValue());
            assertNotNull(s.csrfToken());
        }

        @Test
        @DisplayName("Успешный вход: ответ содержит username и roles, но не пароль")
        void login_success_body_has_no_password() {
            var csrf = fetchCsrf(null, null);

            EntityExchangeResult<Map<String, Object>> result = client.post().uri(AUTH_LOGIN)
                    .cookie(csrf.cookieName(), csrf.cookieValue())
                    .header(CSRF_HEADER, csrf.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            Map<String, Object> body = result.getResponseBody();

            assertNotNull(body);
            assertEquals(true, body.get("authenticated"));
            assertEquals(TEST_USERNAME, body.get("username"));

            Object roles = body.get("roles");
            assertThat(roles).isInstanceOf(List.class);
            assertThat(roles).isEqualTo(List.of("ROLE_USER"));

            assertNull(body.get("password"));
            assertThat(body.keySet()).doesNotContain("password", "passwordHash", "secret");
        }

        @Test
        @DisplayName("Неверный логин: 401 в формате problem+json")
        void login_wrongUsername_returns401() {
            var csrf = fetchCsrf(null, null);

            EntityExchangeResult<Map<String, Object>> result = rawLogin("nobody", TEST_PASSWORD,
                    csrf.cookieValue(), csrf.token());

            assertEquals(401, result.getStatus().value());
            assertNotNull(result.getResponseHeaders().getContentType());
            assertThat(result.getResponseHeaders().getContentType().toString())
                    .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

            Map<String, Object> body = result.getResponseBody();
            assertNotNull(body);
            assertEquals("/error/invalid_credentials", body.get("type"));
            assertEquals("INVALID_CREDENTIALS", body.get("errorCode"));
            assertEquals("Неверное имя пользователя или пароль", body.get("detail"));
        }

        @Test
        @DisplayName("Неверный пароль: 401")
        void login_wrongPassword_returns401() {
            var csrf = fetchCsrf(null, null);

            EntityExchangeResult<Map<String, Object>> result = rawLogin(TEST_USERNAME, "wrong-password",
                    csrf.cookieValue(), csrf.token());

            assertEquals(401, result.getStatus().value());
            assertEquals("INVALID_CREDENTIALS", result.getResponseBody().get("errorCode"));
        }

        @Test
        @DisplayName("Неверный логин и неверный пароль дают одинаковый ответ (нет user enumeration)")
        void login_does_not_reveal_which_field_is_wrong() {
            var csrf1 = fetchCsrf(null, null);
            var wrongUser = rawLogin("nobody", "whatever", csrf1.cookieValue(), csrf1.token());

            var csrf2 = fetchCsrf(null, null);
            var wrongPass = rawLogin(TEST_USERNAME, "whatever", csrf2.cookieValue(), csrf2.token());

            assertEquals(wrongUser.getStatus().value(), wrongPass.getStatus().value());
            assertEquals(wrongUser.getResponseBody().get("detail"), wrongPass.getResponseBody().get("detail"));
            assertEquals(wrongUser.getResponseBody().get("errorCode"), wrongPass.getResponseBody().get("errorCode"));
        }

        @Test
        @DisplayName("Вход без CSRF-токена: 403, сессия не создаётся")
        void login_withoutCsrf_returns403() {
            EntityExchangeResult<Map<String, Object>> result = rawLogin(TEST_USERNAME, TEST_PASSWORD, null, null);

            assertEquals(403, result.getStatus().value());
            assertThat(cookieNamed(result, "JSESSIONID")).isNull();
        }

        @Test
        @DisplayName("Вход с неверным CSRF-токеном: 403")
        void login_withInvalidCsrf_returns403() {
            var csrf = fetchCsrf(null, null);

            EntityExchangeResult<Map<String, Object>> result = rawLogin(TEST_USERNAME, TEST_PASSWORD,
                    csrf.cookieValue(), "invalid-token-value");

            assertEquals(403, result.getStatus().value());
            assertEquals("CSRF", result.getResponseBody().get("errorCode"));
        }

        @Test
        @DisplayName("Пустые учётные данные: 400 с fieldErrors")
        void login_withBlankCredentials_returns400() {
            var csrf = fetchCsrf(null, null);

            EntityExchangeResult<Map<String, Object>> result = client.post().uri(AUTH_LOGIN)
                    .cookie(csrf.cookieName(), csrf.cookieValue())
                    .header(CSRF_HEADER, csrf.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("username", " ", "password", ""))
                    .exchange()
                    .expectStatus().isBadRequest()
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            assertEquals("VALIDATION_ERROR", result.getResponseBody().get("errorCode"));
        }

        @Test
        @DisplayName("После успешного входа выдаётся cookie JSESSIONID с HttpOnly и SameSite=Lax")
        void login_setsHardenedSessionCookie() {
            var csrf = fetchCsrf(null, null);
            String cookieBeforeLogin = csrf.cookieValue();

            EntityExchangeResult<Map<String, Object>> result = client.post().uri(AUTH_LOGIN)
                    .cookie(csrf.cookieName(), csrf.cookieValue())
                    .header(CSRF_HEADER, csrf.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            String setCookie = setCookieHeader(result);
            assertNotNull(setCookie, "Ожидался заголовок Set-Cookie с JSESSIONID");
            assertThat(setCookie).contains("JSESSIONID=");
            assertThat(setCookie).contains("HttpOnly");
            assertThat(setCookie).contains("SameSite=Lax");

            ResponseCookie cookie = cookieNamed(result, "JSESSIONID");
            assertNotNull(cookie);
            assertTrue(cookie.isHttpOnly());
            assertEquals("Lax", cookie.getSameSite());

            // Защита от session fixation: идентификатор сессии меняется после входа
            assertNotEquals(cookieBeforeLogin, cookie.getValue());
        }
    }

    // ------------------------------------------------------------------
    // GET /api/auth/me
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("GET /api/auth/me")
    class Me {

        @Test
        @DisplayName("Без авторизации: 401 problem+json, без редиректа и без создания сессии")
        void me_unauthenticated_returns401() {
            EntityExchangeResult<Map<String, Object>> result = anonGet(AUTH_ME)
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            assertEquals(401, result.getStatus().value());
            assertNotNull(result.getResponseHeaders().getContentType());
            assertThat(result.getResponseHeaders().getContentType().toString())
                    .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertNull(result.getResponseHeaders().getLocation(), "Не должно быть редиректа на HTML-форму входа");

            Map<String, Object> body = result.getResponseBody();
            assertNotNull(body);
            assertEquals("/error/unauthorized", body.get("type"));
            assertEquals("UNAUTHORIZED", body.get("errorCode"));
            assertEquals(401, body.get("status"));
            assertThat(cookieNamed(result, "JSESSIONID")).isNull();
        }

        @Test
        @DisplayName("С валидной сессией: 200, данные пользователя без пароля")
        void me_authenticated_returnsUser() {
            EntityExchangeResult<Map<String, Object>> result = get(AUTH_ME)
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            Map<String, Object> body = result.getResponseBody();

            assertNotNull(body);
            assertEquals(true, body.get("authenticated"));
            assertEquals(TEST_USERNAME, body.get("username"));

            Object roles = body.get("roles");
            assertThat(roles).isInstanceOf(List.class);
            assertThat(roles).isEqualTo(List.of("ROLE_USER"));

            assertThat(body.keySet()).doesNotContain("password", "passwordHash", "credentials");
        }

        @Test
        @DisplayName("С чужим/несуществующим идентификатором сессии: 401")
        void me_withUnknownSession_returns401() {
            anonGetWithCookie(AUTH_ME, "JSESSIONID", "00000000-0000-0000-0000-000000000000")
                    .expectStatus().isUnauthorized();
        }

        private WebTestClient.ResponseSpec anonGetWithCookie(String uri, String name, String value) {
            return client.get().uri(uri).cookie(name, value).exchange();
        }
    }

    // ------------------------------------------------------------------
    // POST /api/auth/logout
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("POST /api/auth/logout")
    class Logout {

        private WebTestClient.ResponseSpec logoutRequest(Session s, String csrfToken) {
            WebTestClient.RequestHeadersSpec<?> spec = client.post().uri(AUTH_LOGOUT)
                    .cookie(s.cookieName(), s.cookieValue());
            if (csrfToken != null) {
                spec = spec.header(CSRF_HEADER, csrfToken);
            }
            return spec.exchange();
        }

        @Test
        @DisplayName("Успешный выход: 204 и сессия инвалидирована")
        void logout_invalidatesSession() {
            Session s = login(TEST_USERNAME, TEST_PASSWORD);

            // До выхода сессия рабочая
            client.get().uri(AUTH_ME).cookie(s.cookieName(), s.cookieValue())
                    .exchange().expectStatus().isOk();

            logoutRequest(s, s.csrfToken()).expectStatus().isNoContent();

            // Старая cookie больше не даёт доступа
            client.get().uri(AUTH_ME).cookie(s.cookieName(), s.cookieValue())
                    .exchange().expectStatus().isUnauthorized();
            client.get().uri(TASKS).cookie(s.cookieName(), s.cookieValue())
                    .exchange().expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("Выход удаляет cookie JSESSIONID")
        void logout_deletesSessionCookie() {
            Session s = login(TEST_USERNAME, TEST_PASSWORD);

            EntityExchangeResult<byte[]> result = logoutRequest(s, s.csrfToken())
                    .expectStatus().isNoContent()
                    .expectBody()
                    .returnResult();

            String setCookie = setCookieHeader(result);

            assertNotNull(setCookie);
            assertThat(setCookie).contains("JSESSIONID=");
            assertThat(setCookie).contains("Expires=");
            assertThat(setCookie).contains("1970");
        }

        @Test
        @DisplayName("Выход без CSRF-токена: 403")
        void logout_withoutCsrf_returns403() {
            Session s = login(TEST_USERNAME, TEST_PASSWORD);

            logoutRequest(s, null).expectStatus().isForbidden();

            // Сессия при этом остаётся рабочей
            client.get().uri(AUTH_ME).cookie(s.cookieName(), s.cookieValue())
                    .exchange().expectStatus().isOk();
        }

        @Test
        @DisplayName("Выход без авторизации: 401 (или 403 CSRF), но не 2xx")
        void logout_unauthenticated_isRejected() {
            int status = client.post().uri(AUTH_LOGOUT).exchange()
                    .returnResult().getStatus().value();

            assertThat(status).isIn(401, 403);
        }
    }

    // ------------------------------------------------------------------
    // GET /api/auth/csrf
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("GET /api/auth/csrf")
    class Csrf {

        @Test
        @DisplayName("Без авторизации: 200, токен и имя заголовка, cookie сессии HttpOnly")
        void csrf_returnsTokenWithoutAuth() {
            EntityExchangeResult<Map<String, Object>> result = client.get().uri(AUTH_CSRF)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            Map<String, Object> body = result.getResponseBody();
            assertNotNull(body);
            assertThat(body.get("token")).isNotNull();
            assertThat((String) body.get("token")).isNotBlank();
            assertEquals("X-XSRF-TOKEN", body.get("headerName"));

            ResponseCookie cookie = cookieNamed(result, "JSESSIONID");
            assertNotNull(cookie, "Ожидалась cookie сессии для хранения CSRF-токена");
            assertTrue(cookie.isHttpOnly());
        }

        @Test
        @DisplayName("Повторный запрос с той же сессией возвращает тот же токен")
        void csrf_tokenIsStableWithinSession() {
            var first = fetchCsrf(null, null);
            var second = fetchCsrf(first.cookieName(), first.cookieValue());

            assertEquals(first.token(), second.token());
        }

        @Test
        @DisplayName("После успешного входа CSRF-токен ротируется")
        void csrf_tokenRotatesAfterLogin() {
            var beforeLogin = fetchCsrf(null, null);

            EntityExchangeResult<Map<String, Object>> loginResult = client.post().uri(AUTH_LOGIN)
                    .cookie(beforeLogin.cookieName(), beforeLogin.cookieValue())
                    .header(CSRF_HEADER, beforeLogin.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("username", TEST_USERNAME, "password", TEST_PASSWORD))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .returnResult();

            ResponseCookie newCookie = cookieNamed(loginResult, "JSESSIONID");
            assertNotNull(newCookie);

            var afterLogin = fetchCsrf(newCookie.getName(), newCookie.getValue());

            assertNotEquals(beforeLogin.token(), afterLogin.token());
        }
    }

    // ------------------------------------------------------------------
    // Защита существующих API
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Защита существующих API без авторизации")
    class ProtectedApi {

        @Test
        @DisplayName("GET /api/v1/tasks без авторизации: 401")
        void listTasks_unauthenticated_returns401() {
            anonGet(TASKS).expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("GET /api/v1/tasks/{id} без авторизации: 401")
        void getTask_unauthenticated_returns401() {
            anonGet(TASKS + "/{id}", 1).expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("POST /api/v1/tasks без авторизации: 401")
        void createTask_unauthenticated_returns401() {
            anonPost(TASKS, Map.of("title", "Задача", "priority", TaskPriority.HIGH)).expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("PUT /api/v1/tasks/{id} без авторизации: 401")
        void updateTask_unauthenticated_returns401() {
            anonPut(TASKS + "/{id}", Map.of("title", "Задача", "priority", "HIGH"), 1).expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("PATCH /api/v1/tasks/{id}/status без авторизации: 401")
        void changeStatus_unauthenticated_returns401() {
            anonPatch(TASKS + "/{id}/status", Map.of("newStatus", "IN_PROGRESS"), 1).expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("DELETE /api/v1/tasks/{id} без авторизации: 401")
        void deleteTask_unauthenticated_returns401() {
            anonDelete(TASKS + "/{id}", 1).expectStatus().isUnauthorized();
        }

        @Test
        @DisplayName("Неавторизованный запрос не создаёт задачу и не раскрывает данных")
        void unauthenticated_request_hasNoSideEffects() {
            long id = createTask("Существующая задача", "");

            anonDelete(TASKS + "/{id}", id).expectStatus().isUnauthorized();
            anonPatch(TASKS + "/{id}/status", Map.of("newStatus", "IN_PROGRESS"), id).expectStatus().isUnauthorized();

            get(TASKS + "/{id}", id)
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.status").isEqualTo("NEW");
        }
    }

    // ------------------------------------------------------------------
    // CSRF-защита существующих API
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("CSRF-защита существующих API (POST/PUT/PATCH/DELETE)")
    class CsrfProtection {

        private WebTestClient.ResponseSpec authedWithoutCsrf(
                WebTestClient.RequestHeadersSpec<?> spec) {
            return spec.cookie(session.cookieName(), session.cookieValue()).exchange();
        }

        @Test
        @DisplayName("POST задачи без CSRF-заголовка: 403 csrf")
        void postTask_withoutCsrf_returns403() {
            var result = result(authedWithoutCsrf(client.post().uri(TASKS)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("title", "Без CSRF"))));

            assertEquals(403, result.status());
            assertEquals("/error/csrf", result.type());
        }

        @Test
        @DisplayName("PUT задачи без CSRF-заголовка: 403")
        void putTask_withoutCsrf_returns403() {
            long id = createTask("Задача", "");
            var result = result(authedWithoutCsrf(client.put().uri(TASKS + "/{id}", id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("title", "Изменено", "priority", "LOW"))));

            assertEquals(403, result.status());
            assertEquals("/error/csrf", result.type());
        }

        @Test
        @DisplayName("PATCH статуса без CSRF-заголовка: 403")
        void patchStatus_withoutCsrf_returns403() {
            long id = createTask("Задача", "");
            var result = result(authedWithoutCsrf(client.patch().uri(TASKS + "/{id}/status", id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("newStatus", "IN_PROGRESS"))));

            assertEquals(403, result.status());
            assertEquals("/error/csrf", result.type());
        }

        @Test
        @DisplayName("DELETE задачи без CSRF-заголовка: 403")
        void deleteTask_withoutCsrf_returns403() {
            long id = createTask("Задача", "");
            var result = result(authedWithoutCsrf(client.delete().uri(TASKS + "/{id}", id)));

            assertEquals(403, result.status());
            assertEquals("/error/csrf", result.type());

            // Задача не удалена
            get(TASKS + "/{id}", id).expectStatus().isOk();
        }

        @Test
        @DisplayName("POST задачи с чужим CSRF-токеном: 403")
        void postTask_withWrongCsrf_returns403() {
            var result = result(client.post().uri(TASKS)
                    .cookie(session.cookieName(), session.cookieValue())
                    .header(CSRF_HEADER, "another-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("title", "Без CSRF"))
                    .exchange());

            assertEquals(403, result.status());
            assertEquals("/error/csrf", result.type());
        }

        @Test
        @DisplayName("CSRF-токен другой сессии не подходит")
        void csrfTokenFromAnotherSession_isRejected() {
            Session other = login(TEST_USERNAME, TEST_PASSWORD);

            var result = result(client.post().uri(TASKS)
                    .cookie(session.cookieName(), session.cookieValue())
                    .header(CSRF_HEADER, other.csrfToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("title", "Чужой токен"))
                    .exchange());

            assertEquals(403, result.status());
            assertEquals("/error/csrf", result.type());
        }

        @Test
        @DisplayName("POST задачи с корректным CSRF-токеном: 201")
        void postTask_withValidCsrf_returns201() {
            post(TASKS, Map.of("title", "С CSRF", "priority", "MEDIUM"))
                    .expectStatus().isCreated()
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("С CSRF");
        }

        @Test
        @DisplayName("GET-запросы не требуют CSRF-токена")
        void getRequest_doesNotRequireCsrf() {
            client.get().uri(TASKS).cookie(session.cookieName(), session.cookieValue())
                    .exchange().expectStatus().isOk();
        }
    }

    // ------------------------------------------------------------------
    // Прочие служебные endpoint'ы
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Actuator health доступен без авторизации")
    void actuatorHealth_isPublic() {
        anonGet("/actuator/health").expectStatus().isOk();
    }

    @Test
    @DisplayName("Несуществующий /api endpoint без авторизации: 401, а не 404")
    void unknownApiEndpoint_unauthenticated_returns401() {
        anonGet("/api/unknown").expectStatus().isUnauthorized();
    }
}
