package tn.esprit.meteosentinel.controller;
import jakarta.validation.Valid;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.dto.ActivityInput;
import tn.esprit.meteosentinel.service.ActivityService;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController @Validated @RequestMapping("/api/activities")
public class ActivityController {
 private final ActivityService service;
 public ActivityController(ActivityService service){this.service=service;}
 @PostMapping public ResponseEntity<Activity> create(@RequestBody @Valid ActivityInput input){Activity a=service.create(input);return ResponseEntity.created(URI.create("/api/activities/"+a.id())).body(a);}
 @GetMapping public Map<String,Object> list(@RequestParam(defaultValue="20") @Min(1) @Max(100) int limit,@RequestParam(required=false)UUID offset){return service.list(limit,offset);}
 @GetMapping("/{id}") public Activity get(@PathVariable UUID id){return service.get(id);}
 @PutMapping("/{id}") public Activity update(@PathVariable UUID id,@RequestBody @Valid ActivityInput input){return service.update(id,input);}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable UUID id){service.delete(id);}
}
