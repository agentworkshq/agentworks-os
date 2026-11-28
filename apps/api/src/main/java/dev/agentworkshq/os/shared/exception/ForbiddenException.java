package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;

/** The caller is not allowed to do this. Use a constant with status 403. */
public class ForbiddenException extends BaseException {

    public ForbiddenException(ErrorMessages errorMessage, Object... args) {
        super(errorMessage, args);
    }
}
