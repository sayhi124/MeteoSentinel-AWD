package tn.esprit.service_forecast;

import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class ForecastMetadataController {
    private final String instanceId;
    public ForecastMetadataController(@org.springframework.beans.factory.annotation.Value("${eureka.instance.instance-id}") String instanceId) {
        this.instanceId = instanceId;
    }

    @GetMapping("/api/forecasts/design")
    public Map<String,Object> design() {
        return Map.of("service", "forecast-service", "databaseType", "MongoDB", "businessImplemented", true, "instanceId", instanceId);
    }
}
