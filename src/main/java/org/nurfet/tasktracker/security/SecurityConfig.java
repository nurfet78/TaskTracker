package org.nurfet.tasktracker.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/**
 * Конфигурация Spring Security: сессионная авторизация одного пользователя (in-memory).
 *
 * <ul>
 *     <li>Аутентификация — {@link DaoAuthenticationProvider} + {@link PasswordEncoder} (BCrypt);</li>
 *     <li>Сессия — стандартная HTTP-сессия (cookie JSESSIONID, HttpOnly, SameSite=Lax, Secure в prod);</li>
 *     <li>CSRF — включён, токен хранится в сессии и отдаётся frontend через GET /api/auth/csrf;</li>
 *     <li>Неавторизованный доступ к API — 401 в формате ProblemDetail (без редиректа на HTML-форму);</li>
 *     <li>CORS — только для origin'ов из APP_SECURITY_CORS_ALLOWED_ORIGINS (по умолчанию same-origin).</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    public static final String LOGIN_URL = "/api/auth/login";
    public static final String LOGOUT_URL = "/api/auth/logout";
    public static final String CSRF_URL = "/api/auth/csrf";
    public static final String CSRF_HEADER_NAME = "X-XSRF-TOKEN";
    public static final String SESSION_COOKIE_NAME = "JSESSIONID";

    @Bean
    public SecurityCredentials securityCredentials(SecurityProperties properties, Environment environment) {
        return SecurityCredentials.resolve(properties, Arrays.asList(environment.getActiveProfiles()));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(SecurityCredentials credentials, PasswordEncoder passwordEncoder) {
        // Пароль хранится только в виде хеша (BCrypt), открытый текст в памяти не сохраняется.
        UserDetails user = User.withUsername(credentials.username())
                .password(passwordEncoder.encode(credentials.password()))
                .roles("USER")
                .build();

        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);

        return new ProviderManager(provider);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        HttpSessionCsrfTokenRepository delegate = new HttpSessionCsrfTokenRepository();
        delegate.setHeaderName(CSRF_HEADER_NAME);

        return new CsrfTokenRepository() {

            @Override
            public CsrfToken generateToken(HttpServletRequest request) {
                return delegate.generateToken(request);
            }

            @Override
            public void saveToken(
                    CsrfToken token,
                    HttpServletRequest request,
                    HttpServletResponse response) {

                if (token != null && !CSRF_URL.equals(request.getServletPath())) {
                    return;
                }

                delegate.saveToken(token, request, response);
            }

            @Override
            public CsrfToken loadToken(HttpServletRequest request) {
                return delegate.loadToken(request);
            }
        };
    }

    /**
     * Стратегии, выполняемые после успешной аутентификации:
     * смена идентификатора сессии (защита от session fixation) и удаление старого CSRF-токена,
     * чтобы после входа токен был выдан заново.
     */
    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
        SessionAuthenticationStrategy rotateCsrfToken =
                (authentication, request, response) -> csrfTokenRepository.saveToken(null, request, response);

        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                rotateCsrfToken
        ));
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        if (properties.corsAllowedOrigins().isEmpty()) {
            // Same-origin архитектура (frontend и backend за одним reverse proxy) — CORS не нужен.
            return source;
        }

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.corsAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Content-Type", "Accept", CSRF_HEADER_NAME, "X-Requested-With"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(Duration.ofHours(1));

        source.registerCorsConfiguration("/api/**", configuration);

        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SecurityContextRepository securityContextRepository,
                                                   CsrfTokenRepository csrfTokenRepository,
                                                   SecurityProblemWriter problemWriter,
                                                   @Value("${springdoc.api-docs.enabled:true}") boolean apiDocsEnabled)
            throws Exception {

        http
                .cors(Customizer.withDefaults())
                // CSRF-защита включена для всех небезопасных методов (POST/PUT/PATCH/DELETE).
                // SPA получает токен через GET /api/auth/csrf и передаёт его в заголовке X-XSRF-TOKEN.
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // Не сохраняем неавторизованные запросы для повторения после входа
                // (иначе 401 создавал бы HTTP-сессию).
                .requestCache(RequestCacheConfigurer::disable)
                // Контекст безопасности сохраняется в HTTP-сессию явно (из AuthController после входа).
                .securityContext(context -> context
                        .securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .logout(logout -> logout
                        .logoutUrl(LOGOUT_URL)
                        .deleteCookies(SESSION_COOKIE_NAME)
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value())))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) ->
                                problemWriter.write(response, HttpStatus.UNAUTHORIZED,
                                        "Требуется авторизация",
                                        "Необходимо войти в систему для доступа к этому ресурсу",
                                        "unauthorized"))
                        .accessDeniedHandler((request, response, accessDeniedException) -> {

                            if (accessDeniedException instanceof MissingCsrfTokenException
                                    || accessDeniedException instanceof InvalidCsrfTokenException) {

                                writeCsrfDenied(request, response, problemWriter);
                                return;
                            }

                            problemWriter.write(response, HttpStatus.FORBIDDEN,
                                    "Доступ запрещён",
                                    "Недостаточно прав для выполнения операции",
                                    "forbidden");
                        }))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.POST, LOGIN_URL).permitAll();
                    auth.requestMatchers(HttpMethod.GET, CSRF_URL).permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/info").permitAll();
                    auth.requestMatchers("/error").permitAll();

                    if (apiDocsEnabled) {
                        // Swagger UI доступен только там, где включён springdoc (профиль dev).
                        auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll();
                    }

                    auth.anyRequest().authenticated();
                });

        return http.build();
    }

    /**
     * Ошибка CSRF-проверки. Для неавторизованного клиента отвечаем 401 (клиент должен войти),
     * а для авторизованного — 403 с кодом CSRF. Исключение — сам endpoint входа:
     * анонимный POST /api/auth/login без CSRF-токена получает 403.
     */
    private static void writeCsrfDenied(HttpServletRequest request,
                                        HttpServletResponse response,
                                        SecurityProblemWriter problemWriter) throws IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean authenticated = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        boolean isLoginRequest = HttpMethod.POST.matches(request.getMethod())
                && LOGIN_URL.equals(request.getRequestURI());

        if (!authenticated && !isLoginRequest) {
            problemWriter.write(response, HttpStatus.UNAUTHORIZED,
                    "Требуется авторизация",
                    "Необходимо войти в систему для доступа к этому ресурсу",
                    "unauthorized");
            return;
        }

        problemWriter.write(response, HttpStatus.FORBIDDEN,
                "Ошибка CSRF-защиты",
                "CSRF-токен отсутствует или недействителен",
                "csrf");
    }
}
