package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.projects.entity.Goal;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskComment;
import dev.agentworkshq.os.projects.repository.TaskCommentRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads what an AI call is built from, inside the caller's organization, in one short transaction. The
 * result holds plain values only, so that the call to the provider runs without a database connection.
 * People appear only as the id of the author, which the caller replaces by a neutral label.
 */
@Component
class AiInputLoader {

    /** The most titles of a goal read, to find duplicates. */
    static final int TITLE_LIMIT = 1000;
    /** The most titles of a goal that are sent to the AI. */
    static final int TITLES_SENT = 30;
    /** The most comments of a task that are sent. */
    static final int COMMENT_LIMIT = 30;

    record GoalInput(String productName, String title, String description, List<String> taskTitles) {}

    record Comment(Long authorUserId, String body) {}

    /** Comments are oldest first; {@code moreComments} is true when older ones were left out. */
    record TaskInput(String title, String description, String status, String priority, LocalDate dueDate,
                     List<Comment> comments, boolean moreComments, boolean hasAnyComment) {}

    private final ProjectLookup lookup;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;

    AiInputLoader(ProjectLookup lookup, TaskRepository taskRepository, TaskCommentRepository commentRepository) {
        this.lookup = lookup;
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
    }

    @Transactional(readOnly = true)
    GoalInput goal(Long id) {
        Goal goal = lookup.goal(id);
        List<String> titles = taskRepository.findTitlesByGoal(goal.getId(), PageRequest.of(0, TITLE_LIMIT));
        return new GoalInput(goal.getProduct().getName(), goal.getTitle(), goal.getDescription(), titles);
    }

    @Transactional(readOnly = true)
    TaskInput task(Long id) {
        Task task = lookup.task(id);
        List<TaskComment> newest = commentRepository.findNewest(task.getId(), PageRequest.of(0, COMMENT_LIMIT + 1));
        boolean more = newest.size() > COMMENT_LIMIT;
        List<TaskComment> kept = more ? newest.subList(0, COMMENT_LIMIT) : newest;
        List<Comment> oldestFirst = kept.reversed().stream()
                .map(comment -> new Comment(comment.getAuthorUserId(), comment.getBody())).toList();
        return new TaskInput(task.getTitle(), task.getDescription(), task.getStatus().name(),
                task.getPriority().name(), task.getDueDate(), oldestFirst, more, !newest.isEmpty());
    }
}
