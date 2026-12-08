package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.RateLimit;
import dev.agentworkshq.os.core.RateLimiter;
import dev.agentworkshq.os.core.dto.LoginRequest;
import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.AppException;
import dev.agentworkshq.os.shared.exception.UnauthorizedException;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AuthService {

    /** A verified identity together with the profile returned to the client. */
    public record Login(AuthenticatedUser user, MeResponse profile) {}

    private final UserRepository userRepository;
    private final OrgMemberRepository orgMemberRepository;
    private final ActivityLogService activityLog;
    private final CurrentUserContext currentUser;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;
    // Compared against when the address is unknown, so that both cases take about as long.
    private final String unknownUserHash;

    AuthService(UserRepository userRepository, OrgMemberRepository orgMemberRepository,
                ActivityLogService activityLog, CurrentUserContext currentUser,
                PasswordEncoder passwordEncoder, RateLimiter rateLimiter) {
        this.userRepository = userRepository;
        this.orgMemberRepository = orgMemberRepository;
        this.activityLog = activityLog;
        this.currentUser = currentUser;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Checks the credentials. Not transactional, so that the log entry of a failed attempt is kept
     * although an exception follows. Every failure gives the same error, which does not reveal
     * whether the account exists. Someone without an active membership can log in: they get a profile
     * without organization and can join one through an invite. Attempts are limited per email address,
     * whether or not an account has it.
     */
    public Login authenticate(LoginRequest request) {
        String email = EmailAddresses.normalize(request.email());
        if (!rateLimiter.tryAcquire(RateLimit.LOGIN, "email " + email)) {
            throw new AppException(ErrorMessages.E028);
        }
        Optional<User> found = userRepository.findByEmail(email);
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                found.map(User::getPasswordHash).orElse(unknownUserHash));
        User user = found.orElseThrow(AuthService::invalidCredentials);

        Optional<OrgMember> membership = orgMemberRepository.findActiveByUserId(user.getId());
        Long orgId = membership.map(member -> member.getOrganization().getId()).orElse(null);
        if (!passwordMatches || !user.isActive()) {
            // The creation time keeps accounts apart that were given the same id at different times.
            if (rateLimiter.tryAcquire(RateLimit.LOGIN_FAILURE_LOG,
                    "user " + user.getId() + " " + user.getCreatedOn())) {
                activityLog.record(user.getId(), orgId, CoreActivityAction.LOGIN_FAILED, null);
            }
            throw invalidCredentials();
        }

        activityLog.record(user.getId(), orgId, CoreActivityAction.LOGIN_SUCCESS, null);
        return new Login(new AuthenticatedUser(user.getId(), user.getPasswordVersion()), profile(user, membership));
    }

    @Transactional(readOnly = true)
    public MeResponse currentProfile() {
        User user = userRepository.findById(currentUser.userId())
                .filter(User::isActive)
                .orElseThrow(() -> new UnauthorizedException(ErrorMessages.E003));
        return profile(user, orgMemberRepository.findActiveByUserId(user.getId()));
    }

    /**
     * Records the logout. The session itself is ended by the web layer, which must happen even for an
     * account that was deactivated meanwhile, so the state of the account is not checked and a failure
     * is not passed on.
     */
    public void recordLogout() {
        Long userId = currentUser.userId();
        try {
            Long orgId = orgMemberRepository.findActiveByUserId(userId)
                    .map(member -> member.getOrganization().getId())
                    .orElse(null);
            activityLog.record(userId, orgId, CoreActivityAction.LOGOUT, null);
        } catch (RuntimeException e) {
            log.warn("Logout of user {} could not be recorded: {}", userId, e.getClass().getSimpleName());
        }
    }

    private static MeResponse profile(User user, Optional<OrgMember> membership) {
        return membership.map(ProfileMapper::toMeResponse).orElseGet(() -> ProfileMapper.toMeResponse(user));
    }

    private static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException(ErrorMessages.E010);
    }
}
