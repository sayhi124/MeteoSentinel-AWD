package tn.esprit.gateway;

import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    @Profile("!static")
    ApplicationRunner logStrategies(LoadBalancerClientFactory factory) {
        return args -> {
            var logger = LoggerFactory.getLogger(GatewayApplication.class);
            String service = "service-forecast";
            logger.info("Load balancing {} = {}", service, factory.getInstance(service).getClass().getSimpleName());
        };
    }
}
