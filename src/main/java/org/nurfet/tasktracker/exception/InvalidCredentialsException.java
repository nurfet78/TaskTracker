package org.nurfet.tasktracker.exception;

/**
 * Неверное имя пользователя или пароль.
 * Сообщение намеренно не раскрывает, какое именно поле неверно.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Неверное имя пользователя или пароль");
    }
}
