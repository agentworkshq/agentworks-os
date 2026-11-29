package dev.agentworkshq.os.core.service;

import dev.agentworkshq.os.core.entity.ActivityLog;
import dev.agentworkshq.os.core.repository.ActivityLogRepository;
import dev.agentworkshq.os.core.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ActivityLogService implements ActivityLogger {

    private static final int MAX_DETAIL_LENGTH = 255;

    private final ActivityLogRepository activityLogRepository;
    private final UserRepository userRepository;
    private final CurrentUserContext currentUser;

    ActivityLogService(ActivityLogRepository activityLogRepository, UserRepository userRepository,
                       CurrentUserContext currentUser) {
        this.activityLogRepository = activityLogRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    @Override
    @Transactional
    public void log(ActivityAction action, String detail) {
        record(currentUser.userId(), currentUser.orgId(), action, detail);
    }

    /** For signup and login, where the user is known but not yet logged in. */
    @Transactional
    void record(Long userId, Long orgId, ActivityAction action, String detail) {
        ActivityLog entry = new ActivityLog();
        entry.setUser(userRepository.getReferenceById(userId));
        entry.setOrgId(orgId);
        entry.setAction(action.name());
        entry.setDetail(shorten(detail));
        activityLogRepository.save(entry);
    }

    private static String shorten(String detail) {
        return detail == null || detail.length() <= MAX_DETAIL_LENGTH
                ? detail
                : detail.substring(0, MAX_DETAIL_LENGTH);
    }
}
