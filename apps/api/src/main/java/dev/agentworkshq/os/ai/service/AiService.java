package dev.agentworkshq.os.ai.service;

import dev.agentworkshq.os.ai.dto.AiDataBlock;
import dev.agentworkshq.os.ai.dto.AiGatewayRequest;
import dev.agentworkshq.os.ai.dto.AiGatewayResponse;
import dev.agentworkshq.os.ai.dto.AiPingResponse;
import dev.agentworkshq.os.ai.dto.AiStatusResponse;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.core.service.Role;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ForbiddenException;
import java.util.List;
import org.springframework.stereotype.Service;

/** Setup information and the test call of the AI settings. */
@Service
public class AiService {

    private final AiProperties properties;
    private final DailyOrgQuota quota;
    private final AiGateway gateway;
    private final CurrentUserContext currentUser;

    AiService(AiProperties properties, DailyOrgQuota quota, AiGateway gateway, CurrentUserContext currentUser) {
        this.properties = properties;
        this.quota = quota;
        this.gateway = gateway;
        this.currentUser = currentUser;
    }

    /** The model name and the organization's remaining calls are shown to administrators only. */
    public AiStatusResponse status() {
        boolean admin = currentUser.role() == Role.ADMIN;
        boolean enabled = properties.enabled();
        return new AiStatusResponse(enabled,
                admin && enabled ? properties.groq().model() : null,
                admin && enabled ? quota.remaining(currentUser.orgId()) : null);
    }

    /** Sends a tiny fixed prompt through the gateway, so that it counts against the limits like any call. */
    public AiPingResponse ping() {
        if (currentUser.role() != Role.ADMIN) {
            throw new ForbiddenException(ErrorMessages.E004);
        }
        AiGatewayResponse answer = gateway.complete(new AiGatewayRequest("ping",
                "Reply with the single word pong and nothing else.",
                List.of(new AiDataBlock("check", "ping")), false));
        return new AiPingResponse(true, answer.durationMillis());
    }
}
