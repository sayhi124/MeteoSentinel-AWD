package tn.esprit.service_forecast;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.context.annotation.Import({tn.esprit.integration.DomainEvents.class, tn.esprit.integration.PeerClient.class})
@SpringBootApplication
public class ServiceForecastApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServiceForecastApplication.class, args);
    }

}
