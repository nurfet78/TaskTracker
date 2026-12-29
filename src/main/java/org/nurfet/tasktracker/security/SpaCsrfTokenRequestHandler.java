package org.nurfet.tasktracker.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;

import java.util.function.Supplier;

/**
 * CSRF-обработчик для SPA-клиента.
 *
 * <p>Токен хранится в HTTP-сессии ({@code HttpSessionCsrfTokenRepository}) и выдаётся frontend
 * через {@code GET /api/auth/csrf}. Клиент передаёт его в заголовке {@code X-XSRF-TOKEN} —
 * значение сравнивается с токеном из сессии как есть (без XOR-маскирования, которое нужно
 * только для рендеринга токена в HTML-формах).
 *
 * <p>Токен намеренно не кладётся в атрибуты запроса: тогда обычные GET-запросы
 * не создают сессию с CSRF-токеном, и сессия появляется только после
 * {@code GET /api/auth/csrf} или успешного входа.
 */
public final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
        // Токен не кладём в атрибуты запроса и не форсируем его создание.
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
        return request.getHeader(csrfToken.getHeaderName());
    }
}
