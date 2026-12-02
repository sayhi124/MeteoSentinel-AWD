package tn.esprit.meteosentinel.controller;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import tn.esprit.meteosentinel.service.WeatherAssessmentService;
@RestController
public class WeatherAssessmentController {
 private final WeatherAssessmentService service;
 public WeatherAssessmentController(WeatherAssessmentService service){this.service=service;}
 @GetMapping("/api/activities/{id}/weather-assessment")
 public Map<String,Object> assess(@PathVariable UUID id,@RequestParam String city,@RequestHeader(value="Authorization",required=false)String authorization){
  return service.assess(id,city,authorization);
 }
}
