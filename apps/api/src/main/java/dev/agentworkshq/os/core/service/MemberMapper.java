package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.MemberResponse;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.User;

final class MemberMapper {

    private MemberMapper() {
    }

    /** The user and organization of the membership must already be loaded. */
    static MemberResponse toResponse(OrgMember member) {
        User user = member.getUser();
        return new MemberResponse(user.getId(), user.getName(), user.getEmail(), member.getRole(),
                member.isActive(), member.getOrganization().getOwner().getId().equals(user.getId()));
    }
}
