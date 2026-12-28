package tn.esprit.meteosentinel;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class ServiceFallbackController {
    @RequestMapping("/fallback/services/{service}")
    public ResponseEntity<Map<String,String>> unavailable(@PathVariable String service) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("service", service + "-service", "message", "Service temporarily unavailable"));
    }
}
