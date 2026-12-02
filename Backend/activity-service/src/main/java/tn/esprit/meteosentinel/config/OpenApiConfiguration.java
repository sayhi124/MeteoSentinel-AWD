package tn.esprit.meteosentinel.config;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.oas.annotations.servers.Server;
@Configuration
@OpenAPIDefinition(servers=@Server(url="/"),info=@Info(title="Activity API",version="1.0",description="Implemented CRUD and persistence."))
public class OpenApiConfiguration {}
