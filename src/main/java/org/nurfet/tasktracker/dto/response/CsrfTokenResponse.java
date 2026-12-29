package org.nurfet.tasktracker.dto.response;

/**
 * CSRF-токен для SPA-клиента (double-submit через заголовок X-XSRF-TOKEN).
 *
 * <p>Токен хранится в HTTP-сессии (HttpSessionCsrfTokenRepository) и не доступен
 * межсайтовому злоумышленнику (Same-Origin Policy не даёт прочитать ответ).
 */
public record CsrfTokenResponse(
        String token,
        String headerName
) {
}
