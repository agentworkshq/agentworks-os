package dev.agentworkshq.os.projects.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.projects.dto.GoalProgress;
import dev.agentworkshq.os.projects.entity.GoalHealth;
import dev.agentworkshq.os.projects.entity.GoalStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Every day in these tests is fixed, so that the outcome never depends on when the tests run. */
class GoalHealthCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final GoalProgress NO_TASKS = GoalProgress.EMPTY;

    private static GoalHealth health(GoalStatus status, LocalDate start, LocalDate due, GoalProgress progress) {
        return GoalHealthCalculator.of(status, start, due, progress, TODAY);
    }

    private static GoalHealth active(LocalDate start, LocalDate due, GoalProgress progress) {
        return health(GoalStatus.ACTIVE, start, due, progress);
    }

    /** Total, done, in progress and overdue tasks. */
    private static GoalProgress tasks(int total, int done, int inProgress, int overdue) {
        return GoalProgress.of(total, done, inProgress, overdue);
    }

    @Test
    void anAchievedGoalIsAchievedWhateverItsDatesAndTasksSay() {
        assertThat(health(GoalStatus.ACHIEVED, null, TODAY.minusDays(30), tasks(4, 0, 0, 4)))
                .isEqualTo(GoalHealth.ACHIEVED);
        assertThat(health(GoalStatus.ACHIEVED, null, null, NO_TASKS)).isEqualTo(GoalHealth.ACHIEVED);
    }

    @Test
    void anArchivedGoalIsArchivedWhateverItsDatesAndTasksSay() {
        assertThat(health(GoalStatus.ARCHIVED, null, TODAY.minusDays(30), tasks(4, 0, 0, 4)))
                .isEqualTo(GoalHealth.ARCHIVED);
        assertThat(health(GoalStatus.ARCHIVED, TODAY.plusDays(5), null, NO_TASKS)).isEqualTo(GoalHealth.ARCHIVED);
    }

    @Test
    void anActiveGoalPastItsDueDateAndNotCompleteIsOverdue() {
        assertThat(active(null, TODAY.minusDays(1), tasks(100, 99, 1, 0))).isEqualTo(GoalHealth.OVERDUE);
        assertThat(active(null, TODAY.minusDays(1), NO_TASKS)).isEqualTo(GoalHealth.OVERDUE);
    }

    @Test
    void aCompleteGoalPastItsDueDateIsNotOverdue() {
        assertThat(active(TODAY.minusDays(40), TODAY.minusDays(1), tasks(3, 3, 0, 0))).isEqualTo(GoalHealth.ON_TRACK);
    }

    @Test
    void aGoalDueTodayIsNotOverdueYet() {
        assertThat(active(null, TODAY, tasks(4, 2, 1, 0))).isEqualTo(GoalHealth.ON_TRACK);
        assertThat(active(null, TODAY, tasks(4, 1, 1, 0))).isEqualTo(GoalHealth.AT_RISK);
    }

    @Test
    void aGoalDueWithinSevenDaysWithLessThanHalfDoneIsAtRisk() {
        assertThat(active(TODAY.minusDays(10), TODAY.plusDays(7), tasks(100, 49, 5, 0))).isEqualTo(GoalHealth.AT_RISK);
        assertThat(active(TODAY.minusDays(10), TODAY.plusDays(1), tasks(3, 1, 1, 0))).isEqualTo(GoalHealth.AT_RISK);
    }

    @Test
    void aGoalDueWithinSevenDaysWithHalfDoneOrMoreIsOnTrack() {
        assertThat(active(TODAY.minusDays(10), TODAY.plusDays(7), tasks(100, 50, 5, 0))).isEqualTo(GoalHealth.ON_TRACK);
    }

    @Test
    void aGoalDueInEightDaysOrMoreIsNotAtRiskForItsDateAlone() {
        assertThat(active(TODAY.minusDays(10), TODAY.plusDays(8), tasks(10, 1, 1, 0))).isEqualTo(GoalHealth.ON_TRACK);
    }

    @Test
    void anOverdueTaskPutsAnActiveGoalAtRiskEvenWhenItsDueDateIsFarOrMissing() {
        assertThat(active(TODAY.minusDays(10), TODAY.plusDays(90), tasks(10, 8, 1, 1))).isEqualTo(GoalHealth.AT_RISK);
        assertThat(active(TODAY.minusDays(10), null, tasks(10, 8, 1, 1))).isEqualTo(GoalHealth.AT_RISK);
    }

    @Test
    void aGoalNobodyHasStartedIsNotStarted() {
        // No tasks, no dates.
        assertThat(active(null, null, NO_TASKS)).isEqualTo(GoalHealth.NOT_STARTED);
        // Tasks that are all still to do, and a start date that has not come.
        assertThat(active(TODAY.plusDays(1), TODAY.plusDays(60), tasks(5, 0, 0, 0))).isEqualTo(GoalHealth.NOT_STARTED);
        // No start date at all counts as not reached.
        assertThat(active(null, TODAY.plusDays(60), tasks(5, 0, 0, 0))).isEqualTo(GoalHealth.NOT_STARTED);
    }

    @Test
    void aGoalIsStartedOnceItsStartDateCameOrATaskMoved() {
        assertThat(active(TODAY, TODAY.plusDays(60), NO_TASKS)).isEqualTo(GoalHealth.ON_TRACK);
        assertThat(active(TODAY.minusDays(3), null, tasks(5, 0, 0, 0))).isEqualTo(GoalHealth.ON_TRACK);
        assertThat(active(null, null, tasks(5, 0, 1, 0))).isEqualTo(GoalHealth.ON_TRACK);
        assertThat(active(null, null, tasks(5, 1, 0, 0))).isEqualTo(GoalHealth.ON_TRACK);
    }

    @Test
    void overdueBeatsAtRiskAndAtRiskBeatsNotStarted() {
        // Both overdue and with an overdue task: overdue wins.
        assertThat(active(null, TODAY.minusDays(2), tasks(4, 0, 0, 2))).isEqualTo(GoalHealth.OVERDUE);
        // Not started and due tomorrow with nothing done: at risk wins.
        assertThat(active(TODAY.plusDays(1), TODAY.plusDays(1), tasks(2, 0, 0, 0))).isEqualTo(GoalHealth.AT_RISK);
    }

    @Test
    void theProgressPercentIsTheShareOfDoneTasksRoundedDown() {
        assertThat(tasks(0, 0, 0, 0).percent()).isZero();
        assertThat(tasks(3, 1, 0, 0).percent()).isEqualTo(33);
        assertThat(tasks(3, 2, 0, 0).percent()).isEqualTo(66);
        assertThat(tasks(200, 199, 0, 0).percent()).isEqualTo(99);
        assertThat(tasks(3, 3, 0, 0).percent()).isEqualTo(100);
    }
}
