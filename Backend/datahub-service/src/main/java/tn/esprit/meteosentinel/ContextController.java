package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.PeerClient;

@RestController
@RequestMapping("/api/datahub")
public class ContextController {
    private final PeerClient.Reads peers;

    public ContextController(PeerClient.Reads peers) { this.peers = peers; }

    @GetMapping("/sources/activities/{id}")
    public JsonNode sourceActivity(@PathVariable UUID id,
            @RequestHeader(value="Authorization", required=false) String token) {
        return peers.get("activity-service", "/api/activities/{id}", token, id);
    }
}
