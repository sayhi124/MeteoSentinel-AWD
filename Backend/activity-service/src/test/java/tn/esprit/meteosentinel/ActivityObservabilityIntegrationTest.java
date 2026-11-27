package tn.esprit.meteosentinel;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("discovery-lab")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.config.import=","spring.cloud.config.enabled=false","eureka.client.enabled=false",
    "spring.cloud.discovery.enabled=false","eureka.instance.instance-id=activity-test",
    "management.endpoints.web.exposure.include=health,info,metrics,loggers"
})
class ActivityObservabilityIntegrationTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    org.springframework.cloud.client.discovery.DiscoveryClient discovery;
    private static final AtomicInteger ready=new AtomicInteger(200);
    private static final HttpServer dependency;
    static{try{
        dependency=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        dependency.createContext("/readyz",e->{e.sendResponseHeaders(ready.get(),-1);e.close();});
        dependency.createContext("/collections",e->{e.sendResponseHeaders(200,-1);e.close();});dependency.start();
    }catch(Exception e){throw new ExceptionInInitializerError(e);}}
    @DynamicPropertySource static void settings(DynamicPropertyRegistry r){r.add("activity.qdrant.url",()->"http://127.0.0.1:"+dependency.getAddress().getPort());}
    @AfterAll static void close(){dependency.stop(0);}
    @Autowired TestRestTemplate http;
    @Test void dependencyFailureAffectsReadinessButNotLiveness(){
        try{
            assertEquals(200,http.getForEntity("/actuator/health",Map.class).getStatusCode().value());
            ready.set(503);
            var health=http.getForEntity("/actuator/health",Map.class);assertEquals(503,health.getStatusCode().value());assertEquals("DOWN",health.getBody().get("status"));
            assertEquals(503,http.getForEntity("/actuator/health/readiness",Map.class).getStatusCode().value());
            assertEquals(200,http.getForEntity("/actuator/health/liveness",Map.class).getStatusCode().value());
        }finally{ready.set(200);}
        assertEquals(200,http.getForEntity("/actuator/health",Map.class).getStatusCode().value());
    }
    @Test void exposesInfoAndMetricsButNoEnvironment(){
        var info=http.getForObject("/actuator/info",Map.class);assertEquals("Mohamed Aziz Sayhi",((Map<?,?>)info.get("app")).get("owner"));
        var hello=http.getForEntity("/api/activities/hello",Map.class);assertEquals(200,hello.getStatusCode().value());assertNotNull(hello.getHeaders().getFirst("X-Correlation-Id"));
        assertEquals(200,http.getForEntity("/actuator/metrics/jvm.memory.used",Map.class).getStatusCode().value());
        assertEquals(200,http.getForEntity("/actuator/metrics/http.server.requests",Map.class).getStatusCode().value());
        assertEquals(404,http.getForEntity("/actuator/env",Map.class).getStatusCode().value());
        assertEquals(501,http.getForEntity("/api/activities/recommendations",Map.class).getStatusCode().value());
    }
}
