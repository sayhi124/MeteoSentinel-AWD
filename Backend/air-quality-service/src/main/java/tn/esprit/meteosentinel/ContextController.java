package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.PeerClient;

@RestController
@RequestMapping("/api/air-quality")
public class ContextController {
    private final PeerClient.Reads peers;

    public ContextController(PeerClient.Reads peers) { this.peers = peers; }

    @GetMapping("/{city}/forecast")
    public JsonNode forecast(@PathVariable String city,
            @RequestHeader(value="Authorization", required=false) String token) {
        return peers.get("forecast-service", "/api/forecasts/{city}", token, city);
    }

    @GetMapping("/{city}/quality-reports")
    public JsonNode qualityReports(@PathVariable String city,
            @RequestHeader(value="Authorization", required=false) String token) {
        return peers.get("datahub-service", "/api/datahub/quality?city={city}", token, city);
    }
}
