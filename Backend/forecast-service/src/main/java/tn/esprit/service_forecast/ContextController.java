package tn.esprit.service_forecast;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.PeerClient;

@RestController
@RequestMapping("/api/forecasts")
public class ContextController {
    private final PeerClient.Reads peers;

    public ContextController(PeerClient.Reads peers) { this.peers = peers; }

    @GetMapping("/{city}/observed")
    public JsonNode observed(@PathVariable String city,
            @RequestHeader(value="Authorization", required=false) String token) {
        return peers.get("weather-service", "/api/weather/{city}", token, city);
    }
}
