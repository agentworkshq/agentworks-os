package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityAction;

/** Actions of the projects module. */
enum ProjectActivityAction implements ActivityAction {
    PRODUCT_CREATED,
    PRODUCT_UPDATED,
    PRODUCT_DELETED,
    TEAM_CREATED,
    TEAM_UPDATED,
    TEAM_DELETED,
    TEAM_MEMBER_ADDED,
    TEAM_MEMBER_REMOVED,
    MEMBER_MOVED,
    TASK_CREATED,
    TASK_UPDATED,
    TASK_MOVED,
    TASK_ASSIGNED,
    TASK_DELETED,
    COMMENT_ADDED,
    COMMENT_EDITED,
    COMMENT_DELETED,
    GOAL_CREATED,
    GOAL_UPDATED,
    GOAL_STATUS_CHANGED,
    GOAL_DELETED,
    TASK_GOAL_CHANGED
}
