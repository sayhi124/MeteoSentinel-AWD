package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.PeerClient;

@RestController
@RequestMapping("/api/weather")
public class ContextController {
    private final PeerClient.Reads peers;

    public ContextController(PeerClient.Reads peers) { this.peers = peers; }

    @GetMapping("/{city}/air-quality")
    public JsonNode airQuality(@PathVariable String city,
            @RequestHeader(value="Authorization", required=false) String token) {
        return peers.get("air-quality-service", "/api/air-quality/{city}", token, city);
    }
}
