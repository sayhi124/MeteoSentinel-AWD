package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.integration.DomainEvents;

@Component
public class EventArchive {
    private static final Set<String> SOURCES = Set.of("activity-service", "weather-service", "forecast-service", "air-quality-service", "user-service");
    private final ClickHouseStore store;
    private final ObjectMapper mapper;
    private final DomainEvents.Publisher publisher;
    public EventArchive(ClickHouseStore store, ObjectMapper mapper, DomainEvents.Publisher publisher) {
        this.store = store; this.mapper = mapper; this.publisher = publisher;
    }

    @RabbitListener(queues = {DomainEvents.ARCHIVE, "datahub.activity.events"})
    public void receive(Message message) throws Exception {
        var event = mapper.readTree(message.getBody());
        String source = event.path("producer").asText();
        if (!SOURCES.contains(source) || event.path("schemaVersion").asInt() != 1)
            throw new AmqpRejectAndDontRequeueException("Unsupported event");
        UUID id = UUID.fromString(event.required("eventId").asText());
        store.archive(id, event);
        UUID receiptId = UUID.nameUUIDFromBytes(("receipt:" + id).getBytes(StandardCharsets.UTF_8));
        var receipt = new DomainEvents.Event(receiptId, "EventArchived", 1, "datahub-service", Instant.now(),
                id.toString(), event.path("cityCode").asText(""), "1", Map.of("sourceEventId", id.toString()));
        publisher.publish("receipt." + source, receipt);
    }
}
