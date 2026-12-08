package dev.agentworkshq.os.core;

import dev.agentworkshq.os.core.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRepository;

/**
 * Session based security for a single page application. Signup, login, password reset, looking up and
 * accepting an invite, the public settings, the health check and the API documentation are public, everything else requires
 * a login.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(WebProperties.class)
public class SecurityConfig {

    private static final String HEALTH_PATH = "/api/actuator/health";

    private static final String[] API_DOCS_PATHS = {
            "/api/v3/api-docs",
            "/api/v3/api-docs/**",
            "/api/v3/api-docs.yaml",
            "/api/swagger-ui.html",
            "/api/swagger-ui/**"
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrorHandler errorHandler,
                                            SecurityContextRepository securityContextRepository,
                                            CsrfTokenRepository csrfTokenRepository,
                                            UserRepository userRepository,
                                            @Value("${app.api-docs-enabled}") boolean apiDocsEnabled) {
        if (!apiDocsEnabled) {
            http.addFilterBefore(new DisabledApiDocsFilter(errorHandler), CsrfFilter.class);
        }
        http.addFilterAfter(new OutdatedSessionFilter(userRepository), SecurityContextHolderFilter.class);
        return http
                .authorizeHttpRequests(requests -> {
                    if (apiDocsEnabled) {
                        requests.requestMatchers(HttpMethod.GET, API_DOCS_PATHS).permitAll();
                    }
                    requests.requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login",
                                "/api/auth/forgot-password", "/api/auth/reset-password",
                                "/api/invites/accept").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/invites/info", "/api/public/config").permitAll()
                        .requestMatchers(HttpMethod.GET, HEALTH_PATH).permitAll()
                        .anyRequest().authenticated();
                })
                // The web app reads the XSRF-TOKEN cookie and sends it back in the X-XSRF-TOKEN header.
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                // No redirects: failed requests are answered directly, and logout is an API endpoint.
                .requestCache(RequestCacheConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository(WebProperties web) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        Boolean secure = web.secureCookies();
        if (secure != null) {
            repository.setCookieCustomizer(cookie -> cookie.secure(secure));
        }
        return repository;
    }

    @Bean
    ServletContextInitializer sessionCookieSecurity(WebProperties web) {
        return servletContext -> {
            Boolean secure = web.secureCookies();
            if (secure != null) {
                servletContext.getSessionCookieConfig().setSecure(secure);
            }
        };
    }
}
