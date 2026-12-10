package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.MemberResponse;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.InviteRepository;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService implements MemberDirectory, OrgStats {

    private final OrgMemberRepository orgMemberRepository;
    private final InviteRepository inviteRepository;
    private final CurrentUserContext currentUser;

    MemberService(OrgMemberRepository orgMemberRepository, InviteRepository inviteRepository,
                  CurrentUserContext currentUser) {
        this.orgMemberRepository = orgMemberRepository;
        this.inviteRepository = inviteRepository;
        this.currentUser = currentUser;
    }

    /** Everyone of the caller's organization, ordered by name. Inactive members are marked as such. */
    @Transactional(readOnly = true)
    public Page<MemberResponse> list(Pageable pageable) {
        return orgMemberRepository.findAllInOrg(currentUser.orgId(), pageable).map(MemberMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Contact> contacts(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return orgMemberRepository.findActiveByUserIds(currentUser.orgId(), userIds).stream()
                .map(member -> member.getUser())
                .collect(Collectors.toMap(User::getId, user -> new Contact(user.getName(), user.getEmail())));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Member> members(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return orgMemberRepository.findByUserIds(currentUser.orgId(), userIds).stream()
                .collect(Collectors.toMap(member -> member.getUser().getId(),
                        member -> new Member(member.getUser().getName(),
                                member.isActive() && member.getUser().isActive())));
    }

    @Override
    @Transactional(readOnly = true)
    public long activeMembers(Long orgId) {
        return orgMemberRepository.countActive(orgId);
    }

    @Override
    @Transactional(readOnly = true)
    public long pendingInvites(Long orgId) {
        return inviteRepository.countOpen(orgId, Instant.now());
    }
}
