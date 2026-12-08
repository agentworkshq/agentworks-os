package dev.agentworkshq.os.core;

import dev.agentworkshq.os.core.service.AuthenticatedUser;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Applies {@link RateLimited}. The check runs before the request body is read, so rejected and
 * invalid requests are counted too. Logged-in callers are told apart by their account, others by the
 * client address. Login, signup and password reset always go by the address.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RateLimitProperties.class)
class RateLimitConfig {

    @Bean
    RateLimiter rateLimiter(RateLimitProperties properties) {
        return new RateLimiter(properties, System::nanoTime);
    }

    @Bean
    WebMvcConfigurer rateLimitInterceptors(RateLimiter rateLimiter) {
        HandlerInterceptor interceptor = new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                if (handler instanceof HandlerMethod method) {
                    RateLimited limited = method.getMethodAnnotation(RateLimited.class);
                    if (limited != null && !rateLimiter.tryAcquire(limited.value(), caller(limited.value(), request))) {
                        throw new AppException(ErrorMessages.E028);
                    }
                }
                return true;
            }
        };
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor);
            }
        };
    }

    private static String caller(RateLimit limit, HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!limit.countsByAddress() && authentication != null
                && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return "user " + user.userId();
        }
        return "address " + request.getRemoteAddr();
    }
}
