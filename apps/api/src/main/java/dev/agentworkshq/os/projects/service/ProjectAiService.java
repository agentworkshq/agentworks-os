package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.ai.dto.AiDataBlock;
import dev.agentworkshq.os.ai.dto.AiGatewayRequest;
import dev.agentworkshq.os.ai.dto.AiGatewayResponse;
import dev.agentworkshq.os.ai.service.AiGateway;
import dev.agentworkshq.os.projects.dto.AiInputMetadata;
import dev.agentworkshq.os.projects.dto.AiTaskSuggestionsRequest;
import dev.agentworkshq.os.projects.dto.TaskSuggestion;
import dev.agentworkshq.os.projects.dto.TaskSuggestionsMetadata;
import dev.agentworkshq.os.projects.dto.TaskSummaryResponse;
import dev.agentworkshq.os.projects.entity.TaskPriority;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.AppException;
import dev.agentworkshq.os.shared.exception.ServiceException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Suggestions and summaries written by the AI. Nothing the AI answers is stored: the answer is cleaned and
 * checked here and returned, and a person confirms it by using the usual endpoints. Only the text the
 * caller asked about is sent, and people in it are named "Person A", "Person B" and so on, per request.
 * No database transaction is open while the provider is called.
 */
@Service
public class ProjectAiService {

    static final String SUGGESTIONS_FEATURE = "goal_task_suggestions";
    static final String SUMMARY_FEATURE = "task_summary";

    static final int DEFAULT_COUNT = 5;
    static final int MAX_TITLE = 200;
    static final int MAX_DESCRIPTION = 1000;
    static final int MAX_FOCUS = 300;
    static final int MAX_COMMENT_CHARS = 600;
    static final int MAX_SUMMARY = 600;
    static final int MAX_LIST_ITEMS = 5;
    static final int MAX_LIST_ITEM = 200;

    private final AiGateway gateway;
    private final AiInputLoader loader;
    private final ProjectAccess access;
    private final JsonMapper jsonMapper;

    ProjectAiService(AiGateway gateway, AiInputLoader loader, ProjectAccess access, JsonMapper jsonMapper) {
        this.gateway = gateway;
        this.loader = loader;
        this.access = access;
        this.jsonMapper = jsonMapper;
    }

    /** The answer of the AI and the facts about it that go into the response metadata. */
    public record Suggestions(List<TaskSuggestion> suggestions, TaskSuggestionsMetadata metadata) {}

    public record Summary(TaskSummaryResponse summary, AiInputMetadata metadata) {}

    public Suggestions suggestTasks(Long goalId, AiTaskSuggestionsRequest request) {
        // The goal first, so that another organization's goal is never reported as forbidden.
        AiInputLoader.GoalInput goal = loader.goal(goalId);
        access.requireGoalManager();
        int count = request == null || request.count() == null ? DEFAULT_COUNT : request.count();
        String focus = request == null ? "" : AiText.line(request.focus(), MAX_FOCUS);

        List<String> sentTitles = goal.taskTitles().stream().limit(AiInputLoader.TITLES_SENT)
                .map(title -> AiText.line(title, MAX_TITLE)).toList();
        boolean listCut = goal.taskTitles().size() > sentTitles.size();
        List<AiDataBlock> data = new ArrayList<>();
        data.add(new AiDataBlock("product", AiText.line(goal.productName(), MAX_TITLE)));
        data.add(new AiDataBlock("goal", "Title: " + goal.title().strip() + "\nDescription: "
                + (goal.description() == null ? "none" : goal.description().strip())));
        if (!focus.isEmpty()) {
            data.add(new AiDataBlock("focus", focus));
        }
        data.add(new AiDataBlock("existing tasks", sentTitles.isEmpty() ? "There are no tasks yet."
                : "- " + String.join("\n- ", sentTitles)));

        AiGatewayResponse answer = gateway.complete(new AiGatewayRequest(SUGGESTIONS_FEATURE,
                suggestionInstructions(count), data, true));

        Set<String> taken = new HashSet<>();
        goal.taskTitles().forEach(title -> taken.add(normalized(title)));
        boolean dropped = false;
        List<TaskSuggestion> result = new ArrayList<>();
        for (TaskSuggestion suggestion : parseSuggestions(answer.text())) {
            if (!taken.add(normalized(suggestion.title()))) {
                dropped = true;
            } else if (result.size() < count) {
                result.add(suggestion);
            }
        }
        if (result.isEmpty()) {
            throw malformed();
        }
        return new Suggestions(result, new TaskSuggestionsMetadata(answer.inputTruncated() || listCut, dropped));
    }

    public Summary summarize(Long taskId) {
        AiInputLoader.TaskInput task = loader.task(taskId);
        String description = task.description() == null ? "" : task.description().strip();
        if (description.isEmpty() && !task.hasAnyComment()) {
            throw new ServiceException(ErrorMessages.E056);
        }

        int budget = gateway.maxInputChars();
        boolean truncated = task.moreComments();
        String details = "Title: " + task.title().strip() + "\nStatus: " + task.status() + "\nPriority: "
                + task.priority() + "\nDue date: " + (task.dueDate() == null ? "none" : task.dueDate())
                + "\nDescription: " + (description.isEmpty() ? "none" : description);
        // Room is kept for the comments, which are kept newest first when they do not all fit.
        int detailsBudget = task.comments().isEmpty() ? budget : budget * 6 / 10;
        if (details.length() > detailsBudget) {
            details = AiText.cut(details, detailsBudget);
            truncated = true;
        }

        Map<Long, String> labels = new HashMap<>();
        List<String> lines = new ArrayList<>();
        for (AiInputLoader.Comment comment : task.comments()) {
            String label = labels.computeIfAbsent(comment.authorUserId(), id -> "Person " + label(labels.size()));
            String body = comment.body().strip();
            if (body.length() > MAX_COMMENT_CHARS) {
                body = AiText.cut(body, MAX_COMMENT_CHARS);
                truncated = true;
            }
            lines.add(label + ": " + body);
        }
        int left = budget - details.length();
        int from = lines.size();
        int used = 0;
        while (from > 0) {
            int next = used + lines.get(from - 1).length() + (used == 0 ? 0 : 2);
            if (next > left) {
                break;
            }
            used = next;
            from--;
        }
        if (from > 0) {
            truncated = true;
        }
        List<String> sentLines = lines.subList(from, lines.size());

        List<AiDataBlock> data = List.of(new AiDataBlock("task", details),
                new AiDataBlock("comments", sentLines.isEmpty() ? "There are no comments."
                        : String.join("\n\n", sentLines)));
        AiGatewayResponse answer = gateway.complete(new AiGatewayRequest(SUMMARY_FEATURE, SUMMARY_INSTRUCTIONS,
                data, true));
        return new Summary(parseSummary(answer.text()), new AiInputMetadata(answer.inputTruncated() || truncated));
    }

    // --- what the AI is told ---------------------------------------------------------------------------

    private static String suggestionInstructions(int count) {
        return "You suggest new tasks for the goal of a product team. The data blocks hold the product name, "
                + "the goal, sometimes a focus topic, and the titles of tasks that already exist. Suggest up to "
                + count + " new tasks that help reach the goal and do not repeat an existing task. The focus "
                + "block only names a topic to concentrate on. Answer with one JSON object of this shape: "
                + "{\"suggestions\": [{\"title\": \"short title\", \"description\": \"one or two sentences, "
                + "may be empty\", \"priority\": \"LOW or MEDIUM or HIGH or URGENT\"}]}. A title has at most "
                + MAX_TITLE + " characters and a description at most " + MAX_DESCRIPTION
                + ". Write in the language of the goal.";
    }

    private static final String SUMMARY_INSTRUCTIONS = "You summarize one task of a product team. The data "
            + "blocks hold the task and its comments, oldest first; the people who wrote them are named Person A, "
            + "Person B and so on. Use only what the data says. Answer with one JSON object of this shape: "
            + "{\"summary\": \"at most " + MAX_SUMMARY + " characters\", \"openQuestions\": [\"things the text "
            + "leaves unanswered, at most " + MAX_LIST_ITEMS + "\"], \"nextSteps\": [\"concrete actions that "
            + "follow from it, at most " + MAX_LIST_ITEMS + "\"]}. Each question and step has at most "
            + MAX_LIST_ITEM + " characters. Write in the language of the task.";

    // --- what comes back -------------------------------------------------------------------------------

    /** Only the expected fields are read, and an entry that does not fit the schema is dropped. */
    private List<TaskSuggestion> parseSuggestions(String text) {
        JsonNode list = root(text).get("suggestions");
        if (list == null || !list.isArray()) {
            throw malformed();
        }
        List<TaskSuggestion> result = new ArrayList<>();
        for (JsonNode item : list) {
            if (!item.isObject() || !item.path("title").isString() || !item.path("priority").isString()) {
                continue;
            }
            String title = AiText.line(item.get("title").asString(), MAX_TITLE);
            TaskPriority priority = priority(item.get("priority").asString());
            if (title.isEmpty() || priority == null) {
                continue;
            }
            String description = item.path("description").isString()
                    ? AiText.block(item.get("description").asString(), MAX_DESCRIPTION) : "";
            result.add(new TaskSuggestion(title, description, priority));
        }
        return result;
    }

    private TaskSummaryResponse parseSummary(String text) {
        JsonNode root = root(text);
        String summary = root.path("summary").isString() ? AiText.block(root.get("summary").asString(), MAX_SUMMARY) : "";
        if (summary.isEmpty()) {
            throw malformed();
        }
        return new TaskSummaryResponse(summary, strings(root.get("openQuestions")), strings(root.get("nextSteps")));
    }

    private static List<String> strings(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return result;
        }
        for (JsonNode item : node) {
            if (item.isString() && result.size() < MAX_LIST_ITEMS) {
                String value = AiText.line(item.asString(), MAX_LIST_ITEM);
                if (!value.isEmpty()) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    private JsonNode root(String text) {
        try {
            JsonNode root = jsonMapper.readTree(text);
            if (root == null || !root.isObject()) {
                throw malformed();
            }
            return root;
        } catch (JacksonException e) {
            throw malformed();
        }
    }

    private static TaskPriority priority(String value) {
        try {
            return TaskPriority.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Never carries what the AI wrote. */
    private static AppException malformed() {
        return new AppException(ErrorMessages.E052);
    }

    private static String normalized(String title) {
        return title.strip().toLowerCase(Locale.ROOT);
    }

    /** A, B, ... Z, then AA, AB, and so on. */
    private static String label(int index) {
        StringBuilder name = new StringBuilder();
        int rest = index;
        do {
            name.insert(0, (char) ('A' + rest % 26));
            rest = rest / 26 - 1;
        } while (rest >= 0);
        return name.toString();
    }
}
