package tn.esprit.meteosentinel.discovery;

import java.util.List;
import java.util.Map;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Local workshop endpoints, deliberately absent from normal and secure deployments. */
@RestController @Profile("discovery-lab & !secure")
public class DiscoveryLabController {
    private final DiscoveryClient discovery;
    private final ActivityInstanceClient client;
    public DiscoveryLabController(DiscoveryClient discovery,ActivityInstanceClient client){this.discovery=discovery;this.client=client;}
    @GetMapping("/api/activities/discovery/instances")
    public List<Map<String,Object>> instances(){return discovery.getInstances("activity-service").stream()
            .map(s->Map.<String,Object>of("serviceId",s.getServiceId(),"instanceId",s.getInstanceId(),"host",s.getHost(),"port",s.getPort())).toList();}
    @GetMapping("/api/activities/discovery/call")
    public Map<String,Object> call(){
        if(discovery.getInstances("activity-service").isEmpty())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"No healthy Activity instance in the local registry cache");
        try{return client.hello();}catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Discovered Activity instance could not be reached");}
    }
}
