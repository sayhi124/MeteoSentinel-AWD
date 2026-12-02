package tn.esprit.meteosentinel;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

/** Controlled HTTP upstream; real Gateway circuit-breaker filter and state machine. */
@ActiveProfiles("integration")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties="eureka.client.enabled=false")
@Import(ForecastCircuitBreakerIntegrationTest.ProbeRoutes.class)
class ForecastCircuitBreakerIntegrationTest {
    static final AtomicInteger upstreamStatus=new AtomicInteger(503);
    static final AtomicInteger calls=new AtomicInteger();
    static final HttpServer upstream;
    static {
        try {
            upstream=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            upstream.createContext("/",exchange->{
                calls.incrementAndGet();byte[] body="upstream".getBytes();
                exchange.sendResponseHeaders(upstreamStatus.get(),body.length);
                try(var output=exchange.getResponseBody()){output.write(body);}
            });
            upstream.start();
        } catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    @TestConfiguration
    static class ProbeRoutes {
        @Bean RouteLocator probe(RouteLocatorBuilder builder) {
            return builder.routes().route("circuit-breaker-probe",route->route.path("/probe/forecast")
                .filters(filters->filters.circuitBreaker(config->config.setName("forecastRead")
                    .setFallbackUri("forward:/fallback/forecast").addStatusCode("503")))
                .uri("http://127.0.0.1:"+upstream.getAddress().getPort())).build();
        }
    }
    @LocalServerPort int port;
    @Autowired CircuitBreakerRegistry registry;
    @BeforeEach void reset(){registry.circuitBreaker("forecastRead").reset();calls.set(0);upstreamStatus.set(503);}
    @AfterAll static void close(){upstream.stop(0);}
    HttpResponse<String> get()throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/probe/forecast")).GET().build(),HttpResponse.BodyHandlers.ofString());
    }
    @Test void opensSkipsUpstreamAndRecoversThroughSuccessfulProbes()throws Exception {
        var breaker=registry.circuitBreaker("forecastRead");
        for(int i=0;i<4;i++){var response=get();assertEquals(503,response.statusCode());assertTrue(response.body().contains("\"degraded\":true"));}
        assertEquals(CircuitBreaker.State.OPEN,breaker.getState());int previous=calls.get();
        assertEquals(503,get().statusCode());assertEquals(previous,calls.get());
        upstreamStatus.set(200);breaker.transitionToHalfOpenState();
        assertEquals(200,get().statusCode());assertEquals(200,get().statusCode());
        assertEquals(CircuitBreaker.State.CLOSED,breaker.getState());
    }
    @Test void missingForecastDoesNotCountAsInfrastructureFailure()throws Exception {
        upstreamStatus.set(404);for(int i=0;i<5;i++)assertEquals(404,get().statusCode());
        assertEquals(CircuitBreaker.State.CLOSED,registry.circuitBreaker("forecastRead").getState());
        assertEquals(0,registry.circuitBreaker("forecastRead").getMetrics().getNumberOfFailedCalls());
    }
}
