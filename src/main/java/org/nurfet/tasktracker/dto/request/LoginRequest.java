package org.nurfet.tasktracker.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Учётные данные для входа. Пароль не сохраняется и не логируется.
 */
public record LoginRequest(

        @NotBlank(message = "Укажите имя пользователя")
        @Size(max = 100, message = "Имя пользователя не должно превышать 100 символов")
        String username,

        @NotBlank(message = "Укажите пароль")
        @Size(max = 200, message = "Пароль не должен превышать 200 символов")
        String password
) {

    @Override
    public String toString() {
        // Защита от случайного попадания пароля в лог.
        return "LoginRequest[username=" + username + ", password=***]";
    }
}
