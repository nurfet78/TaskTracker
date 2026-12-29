package org.nurfet.tasktracker;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.nurfet.tasktracker.security.SecurityCredentials;
import org.nurfet.tasktracker.security.SecurityProperties;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Учётные данные приложения: SecurityCredentials")
class SecurityCredentialsTest {

    private static SecurityProperties props(String username, String password) {
        return new SecurityProperties(username, password, List.of());
    }

    @Test
    @DisplayName("dev без переменных окружения: используется admin/admin")
    void devWithoutVariables_usesDefaultCredentials() {
        SecurityCredentials credentials = SecurityCredentials.resolve(props("", ""), List.of("dev"));

        assertEquals("admin", credentials.username());
        assertEquals("admin", credentials.password());
    }

    @Test
    @DisplayName("test без переменных окружения: используется admin/admin")
    void testWithoutVariables_usesDefaultCredentials() {
        SecurityCredentials credentials = SecurityCredentials.resolve(props("", ""), List.of("test"));

        assertEquals("admin", credentials.username());
    }

    @Test
    @DisplayName("dev с заданными переменными: используются они, а не admin/admin")
    void devWithVariables_usesEnvironmentCredentials() {
        SecurityCredentials credentials = SecurityCredentials.resolve(
                props("nuri", "s3cret-value"), List.of("dev"));

        assertEquals("nuri", credentials.username());
        assertEquals("s3cret-value", credentials.password());
    }

    @Test
    @DisplayName("prod без переменных: приложение не запускается")
    void prodWithoutVariables_failsToStart() {
        assertThatThrownBy(() -> SecurityCredentials.resolve(props("", ""), List.of("prod")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SECURITY_USERNAME")
                .hasMessageContaining("APP_SECURITY_PASSWORD");
    }

    @Test
    @DisplayName("prod без профилей (по умолчанию) и без переменных: приложение не запускается")
    void noProfileWithoutVariables_failsToStart() {
        assertThatThrownBy(() -> SecurityCredentials.resolve(props("", ""), List.of()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("prod с паролем admin: приложение не запускается")
    void prodWithDefaultPassword_isRejected() {
        assertThatThrownBy(() -> SecurityCredentials.resolve(props("admin", "admin"), List.of("prod")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SECURITY_PASSWORD");
    }

    @Test
    @DisplayName("prod с паролем admin отклоняется и при другом имени пользователя")
    void prodWithDefaultPasswordAndCustomUsername_isRejected() {
        assertThatThrownBy(() -> SecurityCredentials.resolve(props("nuri", "admin"), List.of("prod")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("prod с явно заданными учётными данными: запуск разрешён")
    void prodWithExplicitCredentials_starts() {
        SecurityCredentials credentials = SecurityCredentials.resolve(
                props("nuri", "very-long-production-password"), List.of("prod"));

        assertEquals("nuri", credentials.username());
        assertEquals("very-long-production-password", credentials.password());
    }

    @Test
    @DisplayName("prod + dev (любой профиль prod): admin/admin не допускается")
    void prodCombinedWithDev_isStillProduction() {
        assertThatThrownBy(() -> SecurityCredentials.resolve(props("", ""), List.of("dev", "prod")))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> SecurityCredentials.resolve(props("admin", "admin"), List.of("dev", "prod")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Задана только одна переменная: ошибка конфигурации")
    void onlyOneVariableSet_failsToStart() {
        assertThatThrownBy(() -> SecurityCredentials.resolve(props("nuri", ""), List.of("dev")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SECURITY_PASSWORD");

        assertThatThrownBy(() -> SecurityCredentials.resolve(props("", "s3cret"), List.of("dev")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_SECURITY_USERNAME");
    }

    @Test
    @DisplayName("Сообщение об ошибке не содержит значения пароля")
    void errorMessage_doesNotContainPassword() {
        String secret = "super-secret-value-12345";

        assertThatThrownBy(() -> SecurityCredentials.resolve(props(secret, ""), List.of("dev")))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain(secret));

        assertThatThrownBy(() -> SecurityCredentials.resolve(props("", secret), List.of("prod")))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain(secret));
    }
}
