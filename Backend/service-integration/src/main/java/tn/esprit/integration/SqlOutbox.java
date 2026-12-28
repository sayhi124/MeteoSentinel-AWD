package tn.esprit.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;

/** Called inside the same database transaction as the business change. */
public class SqlOutbox {
    private static final Logger log = LoggerFactory.getLogger(SqlOutbox.class);
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final DomainEvents.Publisher publisher;
    private final String service;

    public SqlOutbox(JdbcTemplate db, ObjectMapper mapper, DomainEvents.Publisher publisher,
                     @Value("${spring.application.name}") String service) {
        this.db = db;
        this.mapper = mapper;
        this.publisher = publisher;
        this.service = service;
    }

    public void enqueue(String type, String city, Map<String,Object> payload) {
        var event = DomainEvents.Event.change(service, type, city, payload);
        try {
            db.update("INSERT INTO event_outbox (id, body) VALUES (?, ?)",
                    event.eventId().toString(), mapper.writeValueAsString(event));
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("Invalid domain event", ex);
        }
    }

    @Scheduled(fixedDelayString = "${events.poll-ms:3000}", initialDelayString = "${events.poll-ms:3000}")
    public void deliver() {
        var batch = db.query("SELECT body FROM event_outbox ORDER BY id LIMIT 32", (row, i) -> row.getString(1));
        for (String body : batch) {
            try {
                var event = mapper.readValue(body, DomainEvents.Event.class);
                publisher.publish("domain." + service, event);
                db.update("DELETE FROM event_outbox WHERE id = ?", event.eventId().toString());
            } catch (Exception ex) {
                log.warn("Delivery pending for {}", service, ex);
                return;
            }
        }
    }
}
