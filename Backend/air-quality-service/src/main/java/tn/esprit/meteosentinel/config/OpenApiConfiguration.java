package tn.esprit.meteosentinel.config;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;
import io.swagger.v3.oas.annotations.servers.Server;
@Configuration
@OpenAPIDefinition(servers=@Server(url="/"),info=@Info(title="Air-Quality API",version="1.0",description="Design endpoints only. Business operations are planned and return 501."))
public class OpenApiConfiguration {}
