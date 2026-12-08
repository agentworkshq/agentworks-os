package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.RateLimit;
import dev.agentworkshq.os.core.RateLimiter;
import dev.agentworkshq.os.core.dto.ForgotPasswordRequest;
import dev.agentworkshq.os.core.dto.ResetPasswordRequest;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.PasswordResetToken;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.PasswordResetTokenRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.AppException;
import dev.agentworkshq.os.shared.exception.ResourceNotFoundException;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Lets someone who forgot their password set a new one through a link sent to their address. */
@Slf4j
@Service
public class PasswordResetService {

    private static final int MAX_WAITING_REQUESTS = 100;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final OrgMemberRepository orgMemberRepository;
    private final ActivityLogService activityLog;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetMailer mailer;
    private final RateLimiter rateLimiter;
    private final TransactionTemplate transaction;
    private final Duration expiry;
    // Requests are handled one after another off the request thread, so that the response takes the
    // same time whether or not an account has the address.
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(MAX_WAITING_REQUESTS));

    PasswordResetService(UserRepository userRepository, PasswordResetTokenRepository tokenRepository,
                         OrgMemberRepository orgMemberRepository, ActivityLogService activityLog,
                         PasswordEncoder passwordEncoder, PasswordResetMailer mailer, RateLimiter rateLimiter,
                         PlatformTransactionManager transactionManager,
                         @Value("${app.password-reset.expiry-minutes}") long expiryMinutes) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.orgMemberRepository = orgMemberRepository;
        this.activityLog = activityLog;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.rateLimiter = rateLimiter;
        this.transaction = new TransactionTemplate(transactionManager);
        this.expiry = Duration.ofMinutes(expiryMinutes);
    }

    /**
     * Sends a reset link if an active account has the address. The caller is told nothing about that.
     * Requests are limited per email address, whether or not an account has it.
     */
    public void requestReset(ForgotPasswordRequest request) {
        String email = EmailAddresses.normalize(request.email());
        if (!rateLimiter.tryAcquire(RateLimit.FORGOT_PASSWORD, "email " + email)) {
            throw new AppException(ErrorMessages.E028);
        }
        try {
            worker.execute(() -> sendLink(email));
        } catch (RejectedExecutionException e) {
            log.warn("A password reset request was dropped: too many are waiting");
        }
    }

    /** Sets the new password. The token is used up and every session of the account ends. */
    @Transactional
    public void reset(ResetPasswordRequest request) {
        Instant now = now();
        PasswordResetToken token = tokenRepository.lockByTokenHash(InviteTokens.hash(request.token()))
                .filter(found -> found.getUsedAt() == null && found.getExpiresAt().isAfter(now))
                .filter(found -> found.getUser().isActive())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E034));
        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPasswordVersion(user.getPasswordVersion() + 1);
        token.setUsedAt(now);
        record(user, CoreActivityAction.PASSWORD_RESET);
    }

    @PreDestroy
    void stop() throws InterruptedException {
        worker.shutdown();
        if (!worker.awaitTermination(10, TimeUnit.SECONDS)) {
            worker.shutdownNow();
        }
    }

    private void sendLink(String email) {
        try {
            // The mail is sent after the commit, so that the link works as soon as it arrives.
            transaction.execute(status -> issue(email)).ifPresent(mailer::send);
        } catch (RuntimeException e) {
            // Only the type: database errors can quote stored values.
            log.error("A password reset request failed: {}", e.getClass().getName());
        }
    }

    private Optional<PasswordResetMailer.ResetMail> issue(String email) {
        return userRepository.lockByEmail(email).filter(User::isActive).map(user -> {
            // Only the newest link works.
            tokenRepository.findByUserIdAndUsedAtIsNull(user.getId()).forEach(old -> old.setDeleted(true));
            String secret = InviteTokens.newToken();
            PasswordResetToken token = new PasswordResetToken();
            token.setUser(user);
            token.setTokenHash(InviteTokens.hash(secret));
            token.setExpiresAt(now().plus(expiry));
            tokenRepository.save(token);
            record(user, CoreActivityAction.PASSWORD_RESET_REQUESTED);
            return new PasswordResetMailer.ResetMail(user.getId(), user.getEmail(), user.getName(), secret,
                    token.getExpiresAt());
        });
    }

    private void record(User user, CoreActivityAction action) {
        Long orgId = orgMemberRepository.findActiveByUserId(user.getId())
                .map(OrgMember::getOrganization)
                .map(organization -> organization.getId())
                .orElse(null);
        activityLog.record(user.getId(), orgId, action, null);
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
