package dev.agentworkshq.os.core.service;

import java.util.Collection;
import java.util.Map;

/** Names of the people in the caller's organization. Part of the public interface of the core module. */
public interface MemberDirectory {

    record Contact(String name, String email) {}

    /**
     * Looks up users by id. Only active members of the caller's organization are returned, so an id
     * without an entry belongs to nobody the caller may see.
     */
    Map<Long, Contact> contacts(Collection<Long> userIds);

    /** A person with a membership in the caller's organization; {@code active} is false once switched off. */
    record Member(String name, boolean active) {}

    /**
     * Looks up users by id in one batch, deactivated members included. An id without an entry belongs
     * to nobody in the caller's organization, for example because the person was removed from it.
     */
    Map<Long, Member> members(Collection<Long> userIds);
}
