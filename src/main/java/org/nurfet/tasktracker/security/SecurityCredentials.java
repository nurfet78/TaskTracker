package org.nurfet.tasktracker.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Set;

/**
 * Учётные данные единственного пользователя приложения.
 *
 * <p>Правила:
 * <ul>
 *     <li>если {@code APP_SECURITY_USERNAME} и {@code APP_SECURITY_PASSWORD} заданы — используются они;</li>
 *     <li>в профиле {@code prod} учётные данные обязательны, а пароль со значением по умолчанию запрещён;</li>
 *     <li>учётные данные по умолчанию {@code admin/admin} допускаются только в локальных профилях
 *     ({@code dev}, {@code test}) — в том числе при запуске тестов;</li>
 *     <li>во всех остальных случаях приложение не запускается с понятной ошибкой.</li>
 * </ul>
 *
 * <p>Значения пароля никогда не попадают в лог и в текст исключений.
 */
@Slf4j
public final class SecurityCredentials {

    public static final String DEV_DEFAULT_USERNAME = "admin";
    public static final String DEV_DEFAULT_PASSWORD = "admin";

    /** Профили, в которых допустим fallback на учётные данные по умолчанию. */
    private static final Set<String> LOCAL_PROFILES = Set.of("dev", "test");

    /** Значение пароля, которое нельзя использовать в production. */
    private static final String INSECURE_PASSWORD = "admin";

    private static final int RECOMMENDED_MIN_PASSWORD_LENGTH = 12;

    private final String username;
    private final String password;

    private SecurityCredentials(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String username() {
        return username;
    }

    public String password() {
        return password;
    }

    /**
     * Определяет учётные данные приложения по свойствам и активным профилям.
     *
     * @throws IllegalStateException если учётные данные не заданы или недопустимы для текущего окружения
     */
    public static SecurityCredentials resolve(SecurityProperties properties, Collection<String> activeProfiles) {
        boolean production = activeProfiles.contains("prod");
        boolean local = !production && activeProfiles.stream().anyMatch(LOCAL_PROFILES::contains);

        boolean usernameSet = StringUtils.hasText(properties.username());
        boolean passwordSet = StringUtils.hasText(properties.password());

        if (usernameSet != passwordSet) {
            throw new IllegalStateException(
                    "Задана только одна из переменных окружения APP_SECURITY_USERNAME / APP_SECURITY_PASSWORD. "
                            + "Задайте обе переменные.");
        }

        if (usernameSet) {
            String username = properties.username();
            String password = properties.password();

            if (production) {
                validateProductionCredentials(username, password);
            }

            return new SecurityCredentials(username, password);
        }

        if (local) {
            log.warn("APP_SECURITY_USERNAME и APP_SECURITY_PASSWORD не заданы. "
                    + "Используются учётные данные по умолчанию — только для локальной разработки "
                    + "(активные профили: {}).", activeProfiles);
            return new SecurityCredentials(DEV_DEFAULT_USERNAME, DEV_DEFAULT_PASSWORD);
        }

        throw new IllegalStateException(
                "Учётные данные не заданы. Установите переменные окружения "
                        + "APP_SECURITY_USERNAME и APP_SECURITY_PASSWORD."
                        + (production
                                ? " В production учётные данные обязательны."
                                : " Для локального запуска без переменных используйте профиль dev."));
    }

    private static void validateProductionCredentials(String username, String password) {
        if (INSECURE_PASSWORD.equals(password)) {
            throw new IllegalStateException(
                    "Пароль учётной записи совпадает со значением по умолчанию, что недопустимо в production. "
                            + "Задайте надёжный пароль в APP_SECURITY_PASSWORD.");
        }

        if (password.length() < RECOMMENDED_MIN_PASSWORD_LENGTH) {
            log.warn("Пароль в APP_SECURITY_PASSWORD короче {} символов — рекомендуется более длинный пароль.",
                    RECOMMENDED_MIN_PASSWORD_LENGTH);
        }

        if (username.equalsIgnoreCase(DEV_DEFAULT_USERNAME)) {
            log.warn("В production используется стандартное имя пользователя '{}'. Рекомендуется задать другое имя.",
                    DEV_DEFAULT_USERNAME);
        }
    }
}
