package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;

/** Any other application-specific error. */
public class AppException extends BaseException {

    public AppException(ErrorMessages errorMessage, Object... args) {
        super(errorMessage, args);
    }
}
