package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.projects.dto.GoalProgress;
import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import java.time.LocalDate;

/**
 * Decides how a goal is doing. The first rule that applies wins:
 * <ol>
 *   <li>an achieved goal is ACHIEVED and an archived one ARCHIVED;</li>
 *   <li>an active goal whose due date has passed and that is not complete is OVERDUE;</li>
 *   <li>an active goal that is due within the next 7 days (today included) with less than half of its
 *       tasks done, or that has overdue tasks, is AT_RISK;</li>
 *   <li>an active goal with no finished task, no task being worked on and a start date that is missing
 *       or still ahead is NOT_STARTED;</li>
 *   <li>every other goal is ON_TRACK.</li>
 * </ol>
 * All days are UTC days and are passed in, so the result depends on nothing but the arguments.
 */
final class GoalHealthCalculator {

    /** How many days ahead a due date counts as close. */
    static final int DUE_SOON_DAYS = 7;

    /** Progress below this share, in percent, is behind when the due date is close. */
    static final int BEHIND_PERCENT = 50;

    private GoalHealthCalculator() {
    }

    static GoalHealth of(GoalStatus status, LocalDate startDate, LocalDate dueDate, GoalProgress progress,
                         LocalDate today) {
        if (status == GoalStatus.ACHIEVED) {
            return GoalHealth.ACHIEVED;
        }
        if (status == GoalStatus.ARCHIVED) {
            return GoalHealth.ARCHIVED;
        }
        if (dueDate != null && dueDate.isBefore(today) && progress.percent() < 100) {
            return GoalHealth.OVERDUE;
        }
        boolean dueSoon = dueDate != null && !dueDate.isAfter(today.plusDays(DUE_SOON_DAYS));
        if ((dueSoon && progress.percent() < BEHIND_PERCENT) || progress.overdueTasks() > 0) {
            return GoalHealth.AT_RISK;
        }
        boolean startReached = startDate != null && !startDate.isAfter(today);
        if (progress.doneTasks() == 0 && progress.inProgressTasks() == 0 && !startReached) {
            return GoalHealth.NOT_STARTED;
        }
        return GoalHealth.ON_TRACK;
    }
}
