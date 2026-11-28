package dev.agentworkshq.os.shared.exception;

import dev.agentworkshq.os.shared.constants.ErrorMessages;

/** A requested resource does not exist. */
public class ResourceNotFoundException extends BaseException {

    public ResourceNotFoundException(ErrorMessages errorMessage, Object... args) {
        super(errorMessage, args);
    }
}
