package tn.esprit.meteosentinel;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only workshop diagnostic, available only in the local integration profile. */
@RestController
@Profile("integration & !secure")
public class ResilienceDiagnosticsController {
    private final CircuitBreakerRegistry registry;
    public ResilienceDiagnosticsController(CircuitBreakerRegistry registry){this.registry=registry;}
    @GetMapping("/api/gateway/resilience/forecast")
    public Map<String,Object> status() {
        var breaker=registry.circuitBreaker("forecastRead");
        return Map.of("name",breaker.getName(),"state",breaker.getState().name(),
            "failedCalls",breaker.getMetrics().getNumberOfFailedCalls(),
            "successfulCalls",breaker.getMetrics().getNumberOfSuccessfulCalls(),
            "notPermittedCalls",breaker.getMetrics().getNumberOfNotPermittedCalls());
    }
}
