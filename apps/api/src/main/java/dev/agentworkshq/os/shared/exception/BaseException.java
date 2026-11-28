package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;
import lombok.Getter;

/**
 * Parent of all application errors. The {@link ErrorMessages} constant supplies the error code,
 * the message and the HTTP status. Messages reach the client, so arguments must not be sensitive.
 */
@Getter
public abstract class BaseException extends RuntimeException {

    private final ErrorMessages errorMessage;

    protected BaseException(ErrorMessages errorMessage, Object... args) {
        super(args == null || args.length == 0 ? errorMessage.getMessage() : errorMessage.format(args));
        this.errorMessage = errorMessage;
    }
}
