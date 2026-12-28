package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.PeerClient;
import tn.esprit.meteosentinel.repository.ActivityRepository;

@RestController
@RequestMapping("/api/activities")
public class ContextController {
    private final PeerClient.Reads peers;
    private final ActivityRepository activities;

    public ContextController(PeerClient.Reads peers, ActivityRepository activities) {
        this.peers = peers;
        this.activities = activities;
    }

    @GetMapping("/{id}/forecast")
    public JsonNode forecast(@PathVariable UUID id, @RequestParam String city,
            @RequestHeader(value="Authorization", required=false) String token) {
        activities.get(id);
        return peers.get("forecast-service", "/api/forecasts/{city}", token, city);
    }

    @GetMapping("/{id}/preferences")
    public JsonNode preferences(@PathVariable UUID id,
            @RequestHeader(value="Authorization", required=false) String token) {
        activities.get(id);
        return peers.get("user-service", "/api/users/me", token);
    }
}
