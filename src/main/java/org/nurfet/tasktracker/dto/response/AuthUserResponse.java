package org.nurfet.tasktracker.dto.response;

import java.util.List;

/**
 * Информация о текущем пользователе. Пароль и другие секретные данные не передаются.
 */
public record AuthUserResponse(
        boolean authenticated,
        String username,
        List<String> roles
) {

    public static AuthUserResponse authenticated(String username, List<String> roles) {
        return new AuthUserResponse(true, username, roles);
    }
}
