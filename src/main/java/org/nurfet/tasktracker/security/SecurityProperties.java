package org.nurfet.tasktracker.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Настройки безопасности приложения.
 *
 * <p>Значения читаются из переменных окружения (см. application.yaml):
 * <ul>
 *     <li>{@code APP_SECURITY_USERNAME} — логин единственного пользователя;</li>
 *     <li>{@code APP_SECURITY_PASSWORD} — пароль единственного пользователя;</li>
 *     <li>{@code APP_SECURITY_CORS_ALLOWED_ORIGINS} — дополнительные origin'ы для CORS
 *     (через запятую). Пустое значение означает same-origin архитектуру без CORS.</li>
 * </ul>
 *
 * <p>Пароль нигде не логируется и не выводится в ответах.
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        String username,
        String password,
        List<String> corsAllowedOrigins
) {

    public SecurityProperties {
        username = username == null ? "" : username.trim();
        password = password == null ? "" : password;
        corsAllowedOrigins = corsAllowedOrigins == null
                ? List.of()
                : corsAllowedOrigins.stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .toList();
    }
}
