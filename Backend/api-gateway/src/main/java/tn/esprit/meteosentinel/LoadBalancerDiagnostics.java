package tn.esprit.meteosentinel;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class LoadBalancerDiagnostics {
    @Bean
    ApplicationRunner logServiceStrategies(LoadBalancerClientFactory factory) {
        return args -> {
            var logger=LoggerFactory.getLogger(LoadBalancerDiagnostics.class);
            for(String service:new String[]{"activity-service","forecast-service","datahub-service"}) {
                logger.info("Load balancing {} = {}",service,factory.getInstance(service).getClass().getSimpleName());
            }
        };
    }
}
