package tn.esprit.service_forecast;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.bson.Document;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.bind.annotation.*;
@RestController
public class ObservedContextInbox {
 private final MongoTemplate mongo;private final ObjectMapper mapper;
 public ObservedContextInbox(MongoTemplate mongo,ObjectMapper mapper){this.mongo=mongo;this.mapper=mapper;}
 @RabbitListener(queues="forecast-service.context")
 public void received(Message message)throws Exception{
  JsonNode event=mapper.readTree(message.getBody());UUID.fromString(event.required("eventId").asText());
  String key=event.required("producer").asText()+":"+event.path("cityCode").asText();
  long changed=java.time.Instant.parse(event.required("occurredAt").asText()).toEpochMilli();
  Document previous=mongo.findById(key,Document.class,"source_context");
  if(previous!=null&&previous.getLong("changed")>changed)return;
  mongo.upsert(Query.query(Criteria.where("_id").is(key)),new Update().set("changed",changed).set("event",event.toString()),"source_context");
 }
 @GetMapping("/api/forecasts/received-context")
 public List<JsonNode> context(){return mongo.findAll(Document.class,"source_context").stream().map(row->{try{return mapper.readTree(row.getString("event"));}catch(Exception e){throw new IllegalStateException(e);}}).toList();}
}
