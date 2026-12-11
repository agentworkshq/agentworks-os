package dev.agentworkshq.os.ai;

import dev.agentworkshq.os.ai.dto.AiDataBlock;
import dev.agentworkshq.os.ai.dto.AiGatewayRequest;
import dev.agentworkshq.os.ai.dto.AiGatewayResponse;
import dev.agentworkshq.os.ai.service.AiGateway;
import dev.agentworkshq.os.shared.dto.ApiResponse;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Calls the gateway the way another module would, from inside a request of a logged-in user (tests only). */
@RestController
@RequestMapping("/api/test/ai")
public class AiProbeController {

    public record ProbeRequest(String feature, String instructions, List<AiDataBlock> blocks, boolean json) {}

    private final AiGateway gateway;

    public AiProbeController(AiGateway gateway) {
        this.gateway = gateway;
    }

    @PostMapping("/run")
    public ResponseEntity<ApiResponse<AiGatewayResponse>> run(@RequestBody ProbeRequest request) {
        return ResponseEntity.ok(ApiResponse.success("done", gateway.complete(
                new AiGatewayRequest(request.feature(), request.instructions(), request.blocks(), request.json()))));
    }
}
