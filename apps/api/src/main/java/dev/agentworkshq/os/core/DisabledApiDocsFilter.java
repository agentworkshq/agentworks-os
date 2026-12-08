package dev.agentworkshq.os.core;

import dev.agentworkshq.os.shared.constants.ErrorMessages;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Answers 404 for the addresses of the API documentation while it is switched off. */
class DisabledApiDocsFilter extends OncePerRequestFilter {

    private final SecurityErrorHandler errorHandler;

    DisabledApiDocsFilter(SecurityErrorHandler errorHandler) {
        this.errorHandler = errorHandler;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.startsWith("/api/v3/api-docs") || path.startsWith("/api/swagger-ui")) {
            errorHandler.write(ErrorMessages.E001, request, response);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
