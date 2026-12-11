package dev.agentworkshq.os.shared.constants;

import java.util.Locale;
import java.util.Optional;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Error codes returned to clients. The constant name is the stable code, so existing constants are
 * never renamed or reused. Add a constant whenever a feature needs one.
 */
@Getter
public enum ErrorMessages {
    E001(HttpStatus.NOT_FOUND, "Resource not found"),
    E002(HttpStatus.CONFLICT, "Resource already exists"),
    E003(HttpStatus.UNAUTHORIZED, "Authentication required"),
    E004(HttpStatus.FORBIDDEN, "Access denied"),
    E005(HttpStatus.BAD_REQUEST, "Validation failed"),
    E006(HttpStatus.BAD_REQUEST, "Malformed request"),
    E007(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
    E008(HttpStatus.METHOD_NOT_ALLOWED, "Request method not supported"),
    E009(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Media type not supported"),
    E010(HttpStatus.UNAUTHORIZED, "Invalid email or password"),
    E011(HttpStatus.CONFLICT, "An account with this email already exists"),
    E012(HttpStatus.NOT_FOUND, "Product not found"),
    E013(HttpStatus.NOT_FOUND, "Team not found"),
    E014(HttpStatus.NOT_FOUND, "Organization member not found"),
    E015(HttpStatus.NOT_FOUND, "Team member not found"),
    E016(HttpStatus.CONFLICT, "Product still has teams. Delete its teams first"),
    E017(HttpStatus.CONFLICT, "User is already a member of this team"),
    E018(HttpStatus.BAD_REQUEST, "Page number is out of range"),
    E019(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 100"),
    E020(HttpStatus.CONFLICT, "This person is already a member of the organization"),
    E021(HttpStatus.CONFLICT, "There is already a pending invite for this email"),
    E022(HttpStatus.NOT_FOUND, "Invite is invalid or no longer available"),
    E023(HttpStatus.NOT_FOUND, "Invite not found"),
    E024(HttpStatus.CONFLICT, "Only pending or expired invites can be sent again"),
    E025(HttpStatus.CONFLICT, "Only pending invites can be revoked"),
    E026(HttpStatus.FORBIDDEN, "Log in with the invited email address to accept this invite"),
    E027(HttpStatus.BAD_REQUEST, "Name and password are required to create an account"),
    E028(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Try again later"),
    E029(HttpStatus.FORBIDDEN, "You are not an active member of an organization"),
    E030(HttpStatus.CONFLICT, "This account already belongs to another organization"),
    E031(HttpStatus.CONFLICT, "The organization must keep at least one active administrator"),
    E032(HttpStatus.CONFLICT, "The organization owner cannot be demoted, deactivated or removed"),
    E033(HttpStatus.CONFLICT, "You cannot deactivate or remove yourself"),
    E034(HttpStatus.BAD_REQUEST, "Password reset link is invalid or no longer available"),
    E035(HttpStatus.FORBIDDEN, "Signup is disabled"),
    E036(HttpStatus.NOT_FOUND, "Task not found"),
    E037(HttpStatus.BAD_REQUEST, "The assignee must be an active member of the organization"),
    E038(HttpStatus.BAD_REQUEST, "The team does not belong to the product of the task"),
    E039(HttpStatus.BAD_REQUEST, "Tasks can be sorted by createdOn, dueDate or priority"),
    E040(HttpStatus.BAD_REQUEST, "The sort direction must be asc or desc"),
    E041(HttpStatus.NOT_FOUND, "Comment not found"),
    E042(HttpStatus.NOT_FOUND, "Goal not found"),
    E043(HttpStatus.BAD_REQUEST, "The goal owner must be an active member of the organization"),
    E044(HttpStatus.BAD_REQUEST, "The goal does not belong to the product of the task"),
    E045(HttpStatus.CONFLICT, "An archived goal cannot get new tasks"),
    E046(HttpStatus.BAD_REQUEST, "Goals can be sorted by createdOn, dueDate or title"),
    E047(HttpStatus.BAD_REQUEST, "The start date must not be after the due date"),
    E048(HttpStatus.NOT_FOUND, "AI is not configured"),
    E049(HttpStatus.SERVICE_UNAVAILABLE,
            "AI is not available because of a setup problem. Ask an administrator to check the AI settings"),
    E050(HttpStatus.TOO_MANY_REQUESTS, "The AI provider is busy. Try again in %d seconds"),
    E051(HttpStatus.SERVICE_UNAVAILABLE, "The AI provider did not answer in time. Try again later"),
    E052(HttpStatus.BAD_GATEWAY, "The AI provider sent an answer that cannot be used"),
    E053(HttpStatus.BAD_GATEWAY, "The AI answer was not valid JSON"),
    E054(HttpStatus.TOO_MANY_REQUESTS, "Too many AI requests. Try again later"),
    E055(HttpStatus.TOO_MANY_REQUESTS, "The daily AI limit of your organization is used up. Try again tomorrow (UTC)"),
    E056(HttpStatus.BAD_REQUEST, "There is nothing to summarize yet. Add a description or a comment first");

    private final HttpStatus httpStatus;
    private final String message;

    ErrorMessages(HttpStatus httpStatus, String message) {
        this.httpStatus = httpStatus;
        this.message = message;
    }

    /** Fills the placeholders of the message template. */
    public String format(Object... args) {
        return String.format(Locale.ROOT, message, args);
    }

    /** Looks up a constant by its name, returning empty for any other text. */
    public static Optional<ErrorMessages> fromCode(String code) {
        for (ErrorMessages value : values()) {
            if (value.name().equals(code)) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }
}
