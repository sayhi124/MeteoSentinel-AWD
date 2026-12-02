package tn.esprit.meteosentinel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.RoundRobinLoadBalancer;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@ActiveProfiles({"integration","random"})
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.config.import=", "spring.cloud.config.enabled=false",
    "spring.cloud.config.import-check.enabled=false", "eureka.client.enabled=false"
})
class ForecastLoadBalancerIntegrationTest {
    @Autowired LoadBalancerClientFactory factory;
    @Test void randomStrategyAppliesOnlyToForecast() {
        assertInstanceOf(RandomLoadBalancer.class,factory.getInstance("forecast-service"));
        assertInstanceOf(RoundRobinLoadBalancer.class,factory.getInstance("activity-service"));
        assertInstanceOf(RoundRobinLoadBalancer.class,factory.getInstance("datahub-service"));
    }
}
