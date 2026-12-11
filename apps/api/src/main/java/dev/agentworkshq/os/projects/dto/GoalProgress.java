package dev.agentworkshq.os.projects.dto;

/**
 * What the tasks of a goal say about it. Deleted tasks are not counted. A task counts as in progress
 * while it is being worked on or reviewed, and as overdue when it is not done and its due date (UTC)
 * has passed. {@code percent} is the share of finished tasks rounded down, and 0 when there are none.
 */
public record GoalProgress(int totalTasks, int doneTasks, int inProgressTasks, int overdueTasks, int percent) {

    public static final GoalProgress EMPTY = of(0, 0, 0, 0);

    public static GoalProgress of(long total, long done, long inProgress, long overdue) {
        int percent = total <= 0 ? 0 : (int) (done * 100 / total);
        return new GoalProgress((int) total, (int) done, (int) inProgress, (int) overdue, percent);
    }
}
