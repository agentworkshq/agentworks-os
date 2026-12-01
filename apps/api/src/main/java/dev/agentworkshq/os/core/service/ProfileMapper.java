package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.MeResponse;
import dev.agentworkshq.os.core.dto.OrganizationResponse;
import dev.agentworkshq.os.core.dto.UserResponse;
import dev.agentworkshq.os.core.entity.OrgMember;
import dev.agentworkshq.os.core.entity.Organization;
import dev.agentworkshq.os.core.entity.User;

final class ProfileMapper {

    private ProfileMapper() {
    }

    /** The profile of someone who belongs to no organization. */
    static MeResponse toMeResponse(User user) {
        return new MeResponse(new UserResponse(user.getId(), user.getName(), user.getEmail()), null, null);
    }

    /** The user and organization of the membership must already be loaded. */
    static MeResponse toMeResponse(OrgMember member) {
        User user = member.getUser();
        Organization organization = member.getOrganization();
        return new MeResponse(
                new UserResponse(user.getId(), user.getName(), user.getEmail()),
                new OrganizationResponse(organization.getId(), organization.getName(), organization.getSlug()),
                member.getRole());
    }
}
