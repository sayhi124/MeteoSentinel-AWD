package tn.esprit.meteosentinel.client;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
/** Contrat initial de découverte ; appels métier ajoutés après validation. */
@FeignClient(name="weather-service") public interface WeatherClient {
 @GetMapping("/api/weather/design") Map<String,Object> design();
 @GetMapping("/api/weather/{city}") WeatherReading current(@PathVariable("city")String city,@RequestHeader(value="Authorization",required=false)String authorization);
}
