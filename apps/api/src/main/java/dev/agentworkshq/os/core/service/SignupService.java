package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.dto.SignupRequest;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.Organization;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import dev.agentworkshq.os.core.repository.OrganizationRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ResourceAlreadyExistException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignupService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrgMemberRepository orgMemberRepository;
    private final SlugGenerator slugGenerator;
    private final ActivityLogService activityLog;
    private final PasswordEncoder passwordEncoder;

    SignupService(UserRepository userRepository, OrganizationRepository organizationRepository,
                  OrgMemberRepository orgMemberRepository, SlugGenerator slugGenerator,
                  ActivityLogService activityLog, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.orgMemberRepository = orgMemberRepository;
        this.slugGenerator = slugGenerator;
        this.activityLog = activityLog;
        this.passwordEncoder = passwordEncoder;
    }

    /** Creates the user, their organization and the administrator membership, all or nothing. */
    @Transactional
    public MeResponse signUp(SignupRequest request) {
        User user = createUser(request.name(), request.email(), request.password());
        Organization organization = createOrganization(request.orgName().strip(), user);

        OrgMember member = new OrgMember();
        member.setUser(user);
        member.setOrganization(organization);
        member.setRole(Role.ADMIN);
        orgMemberRepository.save(member);

        activityLog.record(user.getId(), organization.getId(), CoreActivityAction.SIGNUP, null);
        return ProfileMapper.toMeResponse(member);
    }

    /** Creates an account. Also used when an invite is accepted by someone who has none. */
    User createUser(String name, String address, String password) {
        String email = EmailAddresses.normalize(address);
        if (userRepository.isEmailTaken(email)) {
            throw new ResourceAlreadyExistException(ErrorMessages.E011);
        }
        User user = new User();
        user.setName(name.strip());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Another signup took the address between the check and the insert.
            throw new ResourceAlreadyExistException(ErrorMessages.E011);
        }
    }

    private Organization createOrganization(String name, User owner) {
        Organization organization = new Organization();
        organization.setName(name);
        organization.setSlug(slugGenerator.uniqueSlug(name));
        organization.setOwner(owner);
        try {
            return organizationRepository.saveAndFlush(organization);
        } catch (DataIntegrityViolationException e) {
            // Another signup took the slug between the check and the insert.
            throw new ResourceAlreadyExistException(ErrorMessages.E002);
        }
    }
}
