package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.PeerClient;

@RestController
@RequestMapping("/api/users")
public class ContextController {
    private final PeerClient.Reads peers;

    public ContextController(PeerClient.Reads peers) { this.peers = peers; }

    @GetMapping("/me/activities/{id}")
    public JsonNode activity(@PathVariable UUID id,
            @RequestHeader(value="Authorization", required=false) String token) {
        return peers.get("activity-service", "/api/activities/{id}", token, id);
    }
}
