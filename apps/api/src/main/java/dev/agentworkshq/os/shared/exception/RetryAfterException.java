package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;
import lombok.Getter;

/** A request was refused for now. The response carries a Retry-After header with the number of seconds. */
@Getter
public class RetryAfterException extends BaseException {

    private final long retryAfterSeconds;

    public RetryAfterException(ErrorMessages errorMessage, long retryAfterSeconds, Object... args) {
        super(errorMessage, args);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
