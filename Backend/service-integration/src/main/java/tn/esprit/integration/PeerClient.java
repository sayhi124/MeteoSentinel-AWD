package tn.esprit.integration;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.resilience4j.circuitbreaker.*;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

@Configuration(proxyBeanMethods = false)
public class PeerClient {
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(PeerClient.class);
    @Bean @LoadBalanced
    RestClient.Builder peerRestBuilder() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(4));
        return RestClient.builder().requestFactory(factory);
    }

    @Bean
    public Reads peerReads(@LoadBalanced RestClient.Builder builder) {
        var config = CircuitBreakerConfig.custom().slidingWindowSize(6).minimumNumberOfCalls(3)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .ignoreExceptions(HttpClientErrorException.class).build();
        return new Reads(builder.build(), CircuitBreakerRegistry.of(config));
    }

    public record Reads(RestClient http, CircuitBreakerRegistry breakers) {
        /** Only callers in the service code select the host and path template. */
        public JsonNode get(String service, String path, String bearer, Object... parameters) {
            long started=System.nanoTime();
            try {
                return breakers.circuitBreaker(service).executeSupplier(() -> {
                    var request = http.get().uri("http://" + service + path, parameters);
                    if (bearer != null) request.header(HttpHeaders.AUTHORIZATION, bearer);
                    return request.retrieve().body(JsonNode.class);
                });
            } catch (HttpClientErrorException ex) {
                throw new ResponseStatusException(ex.getStatusCode(), "Peer rejected the request");
            } catch (RestClientException | CallNotPermittedException | IllegalStateException ex) {
                log.warn("Peer request failed service={} path={} cause={} message={}",service,path,ex.getClass().getSimpleName(),ex.getMessage());
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, service + " unavailable");
            } finally {
                log.info("Peer request completed service={} path={} durationMs={}",service,path,(System.nanoTime()-started)/1_000_000);
            }
        }
    }
}
