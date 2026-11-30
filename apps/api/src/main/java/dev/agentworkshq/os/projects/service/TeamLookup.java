package dev.agentworkshq.os.projects.service;

/** Questions about teams. Part of the public interface of the projects module. */
public interface TeamLookup {

    /** Whether the team exists, is not deleted and belongs to the organization. */
    boolean existsInOrg(Long teamId, Long orgId);
}
