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
}
