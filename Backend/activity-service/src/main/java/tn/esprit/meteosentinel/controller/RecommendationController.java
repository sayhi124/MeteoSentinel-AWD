package tn.esprit.meteosentinel.controller;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import tn.esprit.meteosentinel.service.RecommendationService;
import tn.esprit.meteosentinel.repository.impl.QdrantActivityRepository;
@RestController @Validated @RequestMapping("/api/activities")
public class RecommendationController {
 private final RecommendationService service;private final QdrantActivityRepository repository;
 public RecommendationController(RecommendationService service,QdrantActivityRepository repository){this.service=service;this.repository=repository;}
 @GetMapping("/search") public Object search(@RequestParam @NotBlank @Size(max=500) String q,@RequestParam(defaultValue="10") @Min(1) @Max(50) int limit){return repository.search(q,limit);}
 @GetMapping("/recommendations") public Object recommendations(@RequestParam String city,@RequestParam(defaultValue="outdoor activity") @Size(min=1,max=500) String q,@RequestParam(defaultValue="10") @Min(1) @Max(50) int limit,@RequestParam(defaultValue="50") @DecimalMin("0") @DecimalMax("500") double maxAqi,@RequestHeader(value="Authorization",required=false)String token){return service.recommend(city,q,limit,maxAqi,token);}
 @GetMapping("/{id}/recommendations") public Object slots(@PathVariable UUID id,@RequestParam String city,@RequestParam(defaultValue="50") @DecimalMin("0") @DecimalMax("500") double maxAqi,@RequestHeader(value="Authorization",required=false)String token){return service.slots(id,city,maxAqi,token);}
 @GetMapping("/{id}/cached-assessment") public JsonNode cache(@PathVariable UUID id,@RequestParam String city){return service.cached(id,city);}
}
