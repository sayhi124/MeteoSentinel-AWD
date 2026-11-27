package tn.esprit.meteosentinel.discovery;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
/** Logical name only: Eureka and Spring Cloud LoadBalancer choose the target instance. */
@FeignClient(name="activity-service",contextId="activity-instance-probe")
public interface ActivityInstanceClient {
    @GetMapping("/api/activities/hello") Map<String,Object> hello();
}
