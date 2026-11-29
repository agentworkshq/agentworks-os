package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.MemberResponse;
import dev.agentworkshq.os.core.entity.User;
import dev.agentworkshq.os.core.repository.OrgMemberRepository;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService implements MemberDirectory {

    private final OrgMemberRepository orgMemberRepository;
    private final CurrentUserContext currentUser;

    MemberService(OrgMemberRepository orgMemberRepository, CurrentUserContext currentUser) {
        this.orgMemberRepository = orgMemberRepository;
        this.currentUser = currentUser;
    }

    /** The active members of the caller's organization, ordered by name. */
    @Transactional(readOnly = true)
    public Page<MemberResponse> list(Pageable pageable) {
        return orgMemberRepository.findActive(currentUser.orgId(), pageable).map(member -> {
            User user = member.getUser();
            return new MemberResponse(user.getId(), user.getName(), user.getEmail(), member.getRole());
        });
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
}
