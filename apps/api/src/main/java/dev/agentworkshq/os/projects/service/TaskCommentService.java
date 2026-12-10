package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.MemberDirectory;
import dev.agentworkshq.os.projects.dto.CommentRequest;
import dev.agentworkshq.os.projects.dto.CommentResponse;
import dev.agentworkshq.os.projects.entity.Task;
import dev.agentworkshq.os.projects.entity.TaskComment;
import dev.agentworkshq.os.projects.repository.TaskCommentRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comments on the tasks of the caller's organization. Whoever can see a task can comment on it. The
 * text of a comment is never written to the activity log, only ids.
 */
@Service
public class TaskCommentService {

    private final TaskCommentRepository commentRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final MemberDirectory memberDirectory;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;

    TaskCommentService(TaskCommentRepository commentRepository, ProjectLookup lookup, ProjectAccess access,
                       MemberDirectory memberDirectory, CurrentUserContext currentUser,
                       ActivityLogger activityLogger) {
        this.commentRepository = commentRepository;
        this.lookup = lookup;
        this.access = access;
        this.memberDirectory = memberDirectory;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
    }

    @Transactional
    public CommentResponse add(Long taskId, CommentRequest request) {
        Task task = lookup.task(taskId);
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthorUserId(currentUser.userId());
        comment.setBody(request.body());
        commentRepository.saveAndFlush(comment);
        log(ProjectActivityAction.COMMENT_ADDED, comment);
        return toResponses(List.of(comment)).get(0);
    }

    /** Oldest first. The page's order is fixed, so any sort in the pageable is ignored. */
    @Transactional(readOnly = true)
    public Page<CommentResponse> list(Long taskId, Pageable pageable) {
        Task task = lookup.task(taskId);
        Page<TaskComment> page = commentRepository.findByTask(task.getId(),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        return new PageImpl<>(toResponses(page.getContent()), page.getPageable(), page.getTotalElements());
    }

    @Transactional
    public CommentResponse edit(Long id, CommentRequest request) {
        TaskComment comment = lookup.comment(id);
        access.requireCommentAuthor(comment);
        comment.setBody(request.body());
        // Written now, so that the response carries the new update time.
        commentRepository.flush();
        log(ProjectActivityAction.COMMENT_EDITED, comment);
        return toResponses(List.of(comment)).get(0);
    }

    @Transactional
    public void delete(Long id) {
        TaskComment comment = lookup.comment(id);
        access.requireCommentRemover(comment);
        comment.setDeleted(true);
        log(ProjectActivityAction.COMMENT_DELETED, comment);
    }

    private void log(ProjectActivityAction action, TaskComment comment) {
        activityLogger.log(action, "comment " + comment.getId() + ", task " + comment.getTask().getId());
    }

    /** The authors of the whole list are looked up with one query. */
    private List<CommentResponse> toResponses(List<TaskComment> comments) {
        if (comments.isEmpty()) {
            return List.of();
        }
        Set<Long> authorIds = comments.stream().map(TaskComment::getAuthorUserId).collect(Collectors.toSet());
        Map<Long, MemberDirectory.Member> authors = memberDirectory.members(authorIds);
        return comments.stream().map(comment -> {
            MemberDirectory.Member author = authors.get(comment.getAuthorUserId());
            Instant created = comment.getCreatedOn();
            Instant updated = comment.getUpdatedOn();
            return new CommentResponse(comment.getId(), comment.getTask().getId(), comment.getBody(),
                    new CommentResponse.Author(comment.getAuthorUserId(),
                            author == null ? null : author.name(), author != null && author.active()),
                    created, updated, updated.isAfter(created));
        }).toList();
    }
}
