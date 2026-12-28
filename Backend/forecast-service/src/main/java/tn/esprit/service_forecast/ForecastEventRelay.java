package tn.esprit.service_forecast;

import java.util.Map;
import org.slf4j.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.integration.DomainEvents;

/** The inserted forecast is its own outbox entry until the broker confirms publication. */
@Component
public class ForecastEventRelay {
    private static final Logger log = LoggerFactory.getLogger(ForecastEventRelay.class);
    private final MongoTemplate mongo;
    private final DomainEvents.Publisher publisher;

    public ForecastEventRelay(MongoTemplate mongo, DomainEvents.Publisher publisher) {
        this.mongo = mongo;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${events.poll-ms:3000}", initialDelayString = "${events.poll-ms:3000}")
    public void deliver() {
        for (var run : mongo.find(Query.query(Criteria.where("pendingPublication").is(true)).limit(32), ForecastRun.class)) {
            var event = new DomainEvents.Event(run.id(), "ForecastUpdated", 1, "forecast-service", run.issuedAt(),
                    run.id().toString(), run.cityCode(), "1", Map.of("runId", run.id().toString()));
            try {
                publisher.publish("domain.forecast-service", event);
                mongo.updateFirst(Query.query(Criteria.where("id").is(run.id())), new Update().unset("pendingPublication"), ForecastRun.class);
            } catch (Exception ex) {
                log.warn("Forecast publication pending for {}", run.id(), ex);
                break;
            }
        }
        mongo.remove(Query.query(Criteria.where("deleted").is(true).and("pendingPublication").ne(true)), ForecastRun.class);
    }
}
