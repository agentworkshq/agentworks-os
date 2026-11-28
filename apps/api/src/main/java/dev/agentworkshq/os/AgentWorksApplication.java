package dev.agentworkshq.os;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// The default in-memory user is excluded so that no generated password is written to the logs.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AgentWorksApplication {

    public static void main(String[] args) {
        // Timestamps are UTC everywhere. This also avoids PostgreSQL rejecting legacy host zone names.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(AgentWorksApplication.class, args);
    }
}
