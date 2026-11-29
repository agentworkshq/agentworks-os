package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.LoginRequest;
import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.UnauthorizedException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** A verified identity together with the profile returned to the client. */
    public record Login(AuthenticatedUser user, MeResponse profile) {}

    private final UserRepository userRepository;
    private final OrgMemberRepository orgMemberRepository;
    private final ActivityLogService activityLog;
    private final CurrentUserContext currentUser;
    private final PasswordEncoder passwordEncoder;
    // Compared against when the address is unknown, so that both cases take about as long.
    private final String unknownUserHash;

    AuthService(UserRepository userRepository, OrgMemberRepository orgMemberRepository,
                ActivityLogService activityLog, CurrentUserContext currentUser,
                PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.orgMemberRepository = orgMemberRepository;
        this.activityLog = activityLog;
        this.currentUser = currentUser;
        this.passwordEncoder = passwordEncoder;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Checks the credentials. Not transactional, so that the log entry of a failed attempt is kept
     * although an exception follows. Every failure gives the same error, which does not reveal
     * whether the account exists.
     */
    public Login authenticate(LoginRequest request) {
        Optional<User> found = userRepository.findByEmail(EmailAddresses.normalize(request.email()));
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                found.map(User::getPasswordHash).orElse(unknownUserHash));
        User user = found.orElseThrow(AuthService::invalidCredentials);

        Optional<OrgMember> membership = orgMemberRepository.findFirstByUserIdOrderByIdAsc(user.getId());
        Long orgId = membership.map(member -> member.getOrganization().getId()).orElse(null);
        if (!passwordMatches || !user.isActive() || membership.isEmpty()) {
            activityLog.record(user.getId(), orgId, CoreActivityAction.LOGIN_FAILED, null);
            throw invalidCredentials();
        }

        activityLog.record(user.getId(), orgId, CoreActivityAction.LOGIN_SUCCESS, null);
        return new Login(new AuthenticatedUser(user.getId(), orgId),
                ProfileMapper.toMeResponse(membership.get()));
    }

    @Transactional(readOnly = true)
    public MeResponse currentProfile() {
        return orgMemberRepository.findByUserIdAndOrganizationId(currentUser.userId(), currentUser.orgId())
                .filter(member -> member.getUser().isActive())
                .map(ProfileMapper::toMeResponse)
                .orElseThrow(() -> new UnauthorizedException(ErrorMessages.E003));
    }

    /** Records the logout. The session itself is ended by the web layer. */
    public void recordLogout() {
        activityLog.log(CoreActivityAction.LOGOUT, null);
    }

    private static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException(ErrorMessages.E010);
    }
}
