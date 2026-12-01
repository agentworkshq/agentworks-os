package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.dto.ActivityLogResponse;
import dev.agentworkshq.os.core.repository.ActivityLogRepository;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reading the activity log. Only administrators may, and only for their own organization. */
@Service
public class ActivityQueryService {

    private final ActivityLogRepository activityLogRepository;
    private final CurrentUserContext currentUser;

    ActivityQueryService(ActivityLogRepository activityLogRepository, CurrentUserContext currentUser) {
        this.activityLogRepository = activityLogRepository;
        this.currentUser = currentUser;
    }

    /** Newest first. The order is fixed by the query, so the pageable must not carry a sort. */
    @Transactional(readOnly = true)
    public Page<ActivityLogResponse> list(Pageable pageable) {
        if (currentUser.role() != Role.ADMIN) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
        return activityLogRepository.findResponsesByOrgId(currentUser.orgId(), pageable);
    }
}
