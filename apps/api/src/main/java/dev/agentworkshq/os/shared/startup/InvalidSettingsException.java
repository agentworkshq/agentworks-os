package dev.agentworkshq.os.shared.startup;

import java.util.List;

/** Thrown at startup when the settings of a production run are missing or unsafe. */
public class InvalidSettingsException extends RuntimeException {

    private final transient List<String> problems;

    public InvalidSettingsException(List<String> problems) {
        super("Invalid settings: " + String.join(" ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
