package tn.esprit.meteosentinel.observability;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Checks real Qdrant HTTP readiness and authenticated collection access, without changing data. */
@Component("qdrant")
@ConditionalOnProperty(name="activity.qdrant.health-enabled",havingValue="true")
public class QdrantHealthIndicator implements HealthIndicator {
    private final HttpClient client;
    private final URI base;
    private final String apiKey;
    private final Duration timeout;

    public QdrantHealthIndicator(@Value("${activity.qdrant.url}") URI base,
            @Value("${activity.qdrant.api-key:}") String apiKey,
            @Value("${activity.qdrant.timeout:2s}") Duration timeout) {
        if (!java.util.Set.of("http","https").contains(base.getScheme()) || base.getHost()==null
                || base.getUserInfo()!=null || base.getRawQuery()!=null || base.getFragment()!=null) {
            throw new IllegalArgumentException("Qdrant URL must be an HTTP(S) origin without embedded credentials");
        }
        if (timeout.isNegative() || timeout.isZero() || timeout.compareTo(Duration.ofSeconds(10))>0) {
            throw new IllegalArgumentException("Qdrant health timeout must be between 0 and 10 seconds");
        }
        this.base=base;this.apiKey=apiKey;this.timeout=timeout;
        this.client=HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @Override public Health health() {
        try {
            int ready=check("/readyz");
            if (ready!=200) return down("READINESS_HTTP_"+ready);
            int access=check("/collections");
            if (access!=200) return down("COLLECTIONS_HTTP_"+access);
            return Health.up().withDetail("database","Qdrant").withDetail("readiness","reachable")
                    .withDetail("collectionAccess","read-only check passed").build();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();return down("INTERRUPTED");
        } catch (Exception e) {
            // No URLs, headers, credentials or raw remote exception text in public health output.
            return down("UNAVAILABLE");
        }
    }
    private int check(String path) throws java.io.IOException,InterruptedException {
        var request=HttpRequest.newBuilder(base.resolve(path)).timeout(timeout).GET();
        if (!apiKey.isBlank())request.header("api-key",apiKey);
        return client.send(request.build(),HttpResponse.BodyHandlers.discarding()).statusCode();
    }
    private Health down(String reason) {
        return Health.down().withDetail("database","Qdrant").withDetail("reason",reason).build();
    }
}
