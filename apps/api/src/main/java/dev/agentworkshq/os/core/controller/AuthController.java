package dev.agentworkshq.os.core.controller;

import dev.agentworkshq.os.core.RateLimit;
import dev.agentworkshq.os.core.RateLimited;
import dev.agentworkshq.os.core.SessionManager;
import dev.agentworkshq.os.core.dto.ForgotPasswordRequest;
import dev.agentworkshq.os.core.dto.LoginRequest;
import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.dto.ResetPasswordRequest;
import dev.agentworkshq.os.core.dto.SignupRequest;
import dev.agentworkshq.os.core.service.AuthService;
import dev.agentworkshq.os.core.service.PasswordResetService;
import dev.agentworkshq.os.core.service.SignupService;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The documentation annotation for responses is written out in full: the envelope has the same name.
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String PROFILE_PATH = "/api/auth/me";
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private final SignupService signupService;
    private final AuthService authService;
    private final SessionManager sessionManager;
    private final PasswordResetService passwordResetService;

    public AuthController(SignupService signupService, AuthService authService, SessionManager sessionManager,
                          PasswordResetService passwordResetService) {
        this.signupService = signupService;
        this.authService = authService;
        this.sessionManager = sessionManager;
        this.passwordResetService = passwordResetService;
    }

    @Operation(summary = "Create an account and its organization")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Account created",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.SIGNUP_CREATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.VALIDATION_FAILED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.SIGNUP_FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Email already used",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.EMAIL_TAKEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.SIGNUP_LIMITED)))
    @RateLimited(RateLimit.SIGNUP)
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<MeResponse>> signUp(@Valid @RequestBody SignupRequest request) {
        MeResponse created = signupService.signUp(request);
        return ResponseEntity.created(URI.create(PROFILE_PATH))
                .body(ApiResponse.success("Account created successfully", created));
    }

    @Operation(summary = "Log in and start a session")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Logged in",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.LOGGED_IN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.LOGIN_INVALID)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Wrong credentials",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.WRONG_CREDENTIALS)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.LOGIN_FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.LOGIN_LIMITED)))
    @RateLimited(RateLimit.LOGIN)
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<MeResponse>> logIn(@Valid @RequestBody LoginRequest request,
                                                         HttpServletRequest httpRequest,
                                                         HttpServletResponse httpResponse) {
        AuthService.Login login = authService.authenticate(request);
        sessionManager.signIn(login.user(), httpRequest, httpResponse);
        return ResponseEntity.ok(ApiResponse.success("Logged in successfully", login.profile()));
    }

    @Operation(summary = "Ask for a link to set a new password")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
            description = "Accepted, whether or not an account has the address", useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.FORGOT_ACCEPTED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.FORGOT_INVALID)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.FORGOT_FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.FORGOT_LIMITED)))
    @RateLimited(RateLimit.FORGOT_PASSWORD)
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request);
        return ResponseEntity.ok(ApiResponse.success(
                "If an account has this address, a reset link is on its way", null));
    }

    @Operation(summary = "Set a new password with the token from the reset link")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Password changed",
            content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.RESET_INVALID)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.RESET_FORBIDDEN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Unknown, used or expired link",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.RESET_UNKNOWN)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.RESET_LIMITED)))
    @RateLimited(RateLimit.RESET_PASSWORD)
    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.reset(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "End the current session")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "Logged out",
            content = @Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON,
                    examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.LOGOUT_UNAUTHENTICATED)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "CSRF token missing",
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.LOGOUT_FORBIDDEN)))
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logOut(HttpServletRequest request, HttpServletResponse response) {
        authService.recordLogout();
        sessionManager.signOut(request, response);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get the logged-in user, their organization and role")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Current user",
            useReturnTypeSchema = true,
            content = @Content(mediaType = JSON, examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.PROFILE)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Not logged in",
            content = @Content(mediaType = JSON,
                    examples = @ExampleObject(name = "example",
                    value = AuthApiExamples.PROFILE_UNAUTHENTICATED)))
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<MeResponse>> me() {
        return ResponseEntity.ok(ApiResponse.success("User retrieved successfully", authService.currentProfile()));
    }
}
