package tn.esprit.meteosentinel;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ForecastFallbackController {
    @GetMapping("/fallback/forecast")
    public ResponseEntity<Map<String,Object>> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
            "service","forecast-service", "degraded",true,
            "message","Forecast temporarily unavailable; no forecast was generated."));
    }
}
