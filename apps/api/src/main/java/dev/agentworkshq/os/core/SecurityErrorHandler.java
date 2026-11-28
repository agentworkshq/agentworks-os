package dev.agentworkshq.os.core;

import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the errors raised by the security filters in the same envelope as all other errors. These
 * never reach the controller advice.
 */
@Slf4j
@Component
class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    SecurityErrorHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) throws IOException {
        write(ErrorMessages.E003, request, response);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException {
        write(ErrorMessages.E004, request, response);
    }

    private void write(ErrorMessages error, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        int status = error.getHttpStatus().value();
        log.warn("{} ({}) on {} {}", error.name(), status, request.getMethod(), request.getRequestURI());
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getOutputStream(),
                ApiResponse.error(error.name(), error.getMessage(), request.getRequestURI()));
    }
}
