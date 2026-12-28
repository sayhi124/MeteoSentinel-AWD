package tn.esprit.meteosentinel.messaging;
import com.fasterxml.jackson.databind.*;
import java.time.Instant;
import java.util.UUID;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.meteosentinel.repository.QdrantContextStore;
import tn.esprit.meteosentinel.service.RecommendationService;
@Component
public class ActivityContextInbox {
 private final ObjectMapper mapper;private final QdrantContextStore store;private final RecommendationService recommendations;
 public ActivityContextInbox(ObjectMapper mapper,QdrantContextStore store,RecommendationService recommendations){this.mapper=mapper;this.store=store;this.recommendations=recommendations;}
 @RabbitListener(queues="activity-service.context")
 public void received(Message message)throws Exception {
  JsonNode event=mapper.readTree(message.getBody());UUID.fromString(event.required("eventId").asText());
  String city=event.path("cityCode").asText().toUpperCase(java.util.Locale.ROOT);
  if(city.isBlank())return;
  String source=event.required("producer").asText();
  String key=source.equals("forecast-service")?"forecast:"+city+":"+event.path("payload").path("runId").asText():source+":"+city;
  JsonNode previous=store.get(key);
  if(previous!=null&&Instant.parse(previous.path("occurredAt").asText()).isAfter(Instant.parse(event.path("occurredAt").asText())))return;
  store.put(key,event);
  recommendations.refresh(city);
 }
}
