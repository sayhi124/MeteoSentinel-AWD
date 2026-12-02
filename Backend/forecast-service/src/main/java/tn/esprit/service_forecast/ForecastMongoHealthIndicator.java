package tn.esprit.service_forecast;

import org.bson.Document;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component("forecastMongo")
public class ForecastMongoHealthIndicator extends AbstractHealthIndicator {
    private final MongoTemplate mongoTemplate;

    public ForecastMongoHealthIndicator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        mongoTemplate.executeCommand(new Document("ping", 1));
        builder.up().withDetail("database", "MongoDB");
    }
}
