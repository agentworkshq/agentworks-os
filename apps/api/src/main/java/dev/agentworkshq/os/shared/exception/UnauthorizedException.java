package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;

/** The caller is not authenticated. Use a constant with status 401. */
public class UnauthorizedException extends BaseException {

    public UnauthorizedException(ErrorMessages errorMessage, Object... args) {
        super(errorMessage, args);
    }
}
