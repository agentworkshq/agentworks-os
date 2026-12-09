package dev.agentworkshq.os.shared.startup;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** Prints the settings problems as a short, readable startup failure instead of a stack trace. */
class InvalidSettingsFailureAnalyzer extends AbstractFailureAnalyzer<InvalidSettingsException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, InvalidSettingsException cause) {
        String description = "The application cannot start with its current settings:\n\n - "
                + String.join("\n - ", cause.problems());
        return new FailureAnalysis(description,
                "Set the variables in the environment or in the .env file and start again.", cause);
    }
}
