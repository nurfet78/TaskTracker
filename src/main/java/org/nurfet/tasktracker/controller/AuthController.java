package org.nurfet.tasktracker.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.nurfet.tasktracker.dto.request.LoginRequest;
import org.nurfet.tasktracker.dto.response.AuthUserResponse;
import org.nurfet.tasktracker.dto.response.CsrfTokenResponse;
import org.nurfet.tasktracker.exception.InvalidCredentialsException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

/**
 * Сессионная авторизация (единственный пользователь, in-memory).
 *
 * <ul>
 *     <li>{@code GET  /api/auth/csrf}   — выдача CSRF-токена (не требует авторизации);</li>
 *     <li>{@code POST /api/auth/login}  — вход, создаёт HTTP-сессию (JSESSIONID);</li>
 *     <li>{@code GET  /api/auth/me}     — информация о текущем пользователе (401 без авторизации);</li>
 *     <li>{@code POST /api/auth/logout} — выход (обрабатывается Spring Security LogoutFilter).</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final CsrfTokenRepository csrfTokenRepository;

    @PostMapping("/login")
    public ResponseEntity<AuthUserResponse> login(@Valid @RequestBody LoginRequest request,
                                                  HttpServletRequest httpRequest,
                                                  HttpServletResponse httpResponse) {

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        } catch (AuthenticationException ex) {
            log.warn("Неудачная попытка входа для пользователя '{}': {}", request.username(),
                    ex.getClass().getSimpleName());
            throw new InvalidCredentialsException();
        }

        // Защита от session fixation: идентификатор сессии меняется после успешного входа,
        // а старый CSRF-токен сбрасывается (frontend запросит новый через /api/auth/csrf).
        sessionAuthenticationStrategy.onAuthentication(authentication, httpRequest, httpResponse);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        log.info("Пользователь '{}' успешно вошёл в систему", authentication.getName());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(AuthUserResponse.authenticated(authentication.getName(), rolesOf(authentication)));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUserResponse> me(Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(AuthUserResponse.authenticated(authentication.getName(), rolesOf(authentication)));
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfTokenResponse> csrf(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken token = csrfTokenRepository.loadToken(request);
        if (token == null) {
            token = csrfTokenRepository.generateToken(request);
            csrfTokenRepository.saveToken(token, request, response);
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new CsrfTokenResponse(token.getToken(), token.getHeaderName()));
    }

    private static List<String> rolesOf(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(Objects::nonNull)
                .filter(authority -> authority.startsWith("ROLE_"))
                .toList();
    }
}
