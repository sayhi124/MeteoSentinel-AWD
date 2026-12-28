package tn.esprit.service_forecast;
import java.util.*;
import org.slf4j.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.integration.DomainEvents;
/** Each immutable pending event is stored atomically with its forecast mutation. */
@Component
public class ForecastEventRelay {
 private final MongoTemplate mongo;private final DomainEvents.Publisher publisher;
 private static final Logger log=LoggerFactory.getLogger(ForecastEventRelay.class);
 public ForecastEventRelay(MongoTemplate mongo,DomainEvents.Publisher publisher){this.mongo=mongo;this.publisher=publisher;}
 @Scheduled(fixedDelayString="${events.poll-ms:3000}",initialDelayString="${events.poll-ms:3000}")
 public void deliver(){
  for(var run:mongo.find(Query.query(Criteria.where("pendingEvents.0").exists(true)).limit(32),ForecastRun.class)){
   for(var pending:run.pendingEvents()){
    var event=new DomainEvents.Event(pending.id(),pending.type(),1,"forecast-service",pending.occurredAt(),pending.id().toString(),run.cityCode(),pending.id().toString(),Map.of("runId",run.id().toString(),"issuedAt",pending.issuedAt(),"hours",pending.hours()));
    try{
     publisher.publish("domain.forecast-service",event);
     mongo.updateFirst(Query.query(Criteria.where("id").is(run.id())),new Update().pull("pendingEvents",new org.bson.Document("id",pending.id().toString())),ForecastRun.class);
    }catch(Exception error){log.warn("Forecast event pending {}",pending.id());return;}
   }
  }
  mongo.remove(Query.query(Criteria.where("deleted").is(true).and("pendingEvents").size(0)),ForecastRun.class);
 }
}
