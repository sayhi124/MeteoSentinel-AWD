package tn.esprit.meteosentinel;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
@org.springframework.context.annotation.Import({tn.esprit.integration.DomainEvents.class, tn.esprit.integration.PeerClient.class, tn.esprit.integration.SqlOutbox.class, tn.esprit.integration.SqlContextInbox.class})
@SpringBootApplication @EnableFeignClients
public class Application { public static void main(String[] args){SpringApplication.run(Application.class,args);} }
