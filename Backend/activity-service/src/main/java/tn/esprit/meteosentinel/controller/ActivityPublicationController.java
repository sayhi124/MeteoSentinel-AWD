package tn.esprit.meteosentinel.controller;
import java.net.URI;
import java.util.*;
import tn.esprit.meteosentinel.service.ActivityPublicationService;
import tn.esprit.meteosentinel.messaging.FileOutbox;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @ConditionalOnProperty(name="activity.messaging.enabled",havingValue="true")
public class ActivityPublicationController {
 private final ActivityPublicationService service;
 public ActivityPublicationController(ActivityPublicationService service){this.service=service;}
 @PostMapping("/api/activities/{id}/publish")
 public ResponseEntity<?> publish(@PathVariable UUID id,@RequestHeader(value="Idempotency-Key",required=false)String key){
  var entry=service.publish(id,key);return ResponseEntity.accepted().location(URI.create("/api/activities/publications/"+entry.eventId())).body(summary(entry));
 }
 @GetMapping("/api/activities/publications/{eventId}") public Map<String,Object> status(@PathVariable UUID eventId){return summary(service.getStatus(eventId));}
 private Map<String,Object> summary(FileOutbox.Entry entry){return Map.of("eventId",entry.eventId(),"activityId",entry.activityId(),"deliveryStatus",entry.status(),"attempts",entry.attempts(),"meaning","SENT means broker confirmed, not consumer processing confirmed");}
}
