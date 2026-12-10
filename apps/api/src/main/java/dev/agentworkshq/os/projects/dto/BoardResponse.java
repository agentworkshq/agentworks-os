package dev.agentworkshq.os.projects.dto;

import dev.agentworkshq.os.projects.entity.TaskStatus;
import java.util.List;
import java.util.Map;

/** Every status has a column, an empty one included. Each is ordered by position. */
public record BoardResponse(Map<TaskStatus, List<TaskResponse>> columns) {}
