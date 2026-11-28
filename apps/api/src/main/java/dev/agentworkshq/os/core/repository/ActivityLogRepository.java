package dev.agentworkshq.os.core.repository;

import dev.agentworkshq.os.core.entity.ActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
}
