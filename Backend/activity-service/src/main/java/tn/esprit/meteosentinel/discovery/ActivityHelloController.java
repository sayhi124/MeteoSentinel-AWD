package tn.esprit.meteosentinel.discovery;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Technical discovery probe; it does not pretend to compute recommendations. */
@RestController
public class ActivityHelloController {
    private final String instanceId;
    private final int port;
    public ActivityHelloController(@Value("${eureka.instance.instance-id}")String instanceId,@Value("${server.port}")int port){this.instanceId=instanceId;this.port=port;}
    @GetMapping("/api/activities/hello")
    public Map<String,Object> hello(){return Map.of("service","activity-service","owner","Mohamed Aziz Sayhi","instanceId",instanceId,"port",port,"message","Activity discovery probe","businessImplemented",false);}
}
