package tn.esprit.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Each service stores its own validated measurement type in its own SQL database. */
public class MeasurementStore {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final SqlOutbox outbox;
    private final String eventType;

    public MeasurementStore(JdbcTemplate db, ObjectMapper mapper, SqlOutbox outbox, String eventType) {
        this.db = db;
        this.mapper = mapper;
        this.outbox = outbox;
        this.eventType = eventType;
    }

    private String city(String code) {
        if (!code.matches("[a-zA-Z0-9]+(?:[-_][a-zA-Z0-9]+)*") || code.length() > 64)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid city");
        return code.toUpperCase(Locale.ROOT);
    }

    private ObjectNode body(String city, UUID id, Object input) {
        ObjectNode document = mapper.valueToTree(input);
        document.put("id", id.toString());
        document.put("cityCode", city);
        document.put("fetchedAt", Instant.now().toString());
        return document;
    }

    private ObjectNode decode(String value) {
        try { return (ObjectNode) mapper.readTree(value); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("Invalid stored measurement", ex); }
    }

    /** Publish the effective current value, even when a historical row changed. */
    private Map<String,Object> change(String city, UUID id, String operation) {
        Map<String,Object> payload=new LinkedHashMap<>();
        payload.put("id",id.toString());payload.put("operation",operation);
        var current=db.query("SELECT body FROM measurements WHERE city=? ORDER BY valid_ms DESC, id DESC LIMIT 1",
                (row,i)->decode(row.getString(1)),city);
        payload.put("currentAvailable",!current.isEmpty());
        if(!current.isEmpty())payload.put("measurement",current.get(0));
        return payload;
    }

    @Transactional
    public ObjectNode create(String code, UUID id, Instant validAt, Object input) {
        String city = city(code);
        var document = body(city, id, input);
        db.update("INSERT INTO measurements (id, city, valid_ms, body) VALUES (?, ?, ?, ?)",
                id.toString(), city, validAt.toEpochMilli(), document.toString());
        outbox.enqueue(eventType, city, change(city,id,"created"));
        return document;
    }

    public List<ObjectNode> history(String city) {
        return db.query("SELECT body FROM measurements WHERE city=? ORDER BY valid_ms DESC, id DESC",
                (row, i) -> decode(row.getString(1)), city(city));
    }

    public ObjectNode current(String city) {
        return db.query("SELECT body FROM measurements WHERE city=? ORDER BY valid_ms DESC, id DESC LIMIT 1",
                (row, i) -> decode(row.getString(1)), city(city)).stream().findFirst().orElseThrow(this::missing);
    }

    public ObjectNode get(String city, UUID id) {
        return db.query("SELECT body FROM measurements WHERE city=? AND id=?", (row, i) -> decode(row.getString(1)),
                city(city), id.toString()).stream().findFirst().orElseThrow(this::missing);
    }

    @Transactional
    public ObjectNode update(String code, UUID id, Instant validAt, Object input) {
        String city = city(code);
        var document = body(city, id, input);
        if (db.update("UPDATE measurements SET valid_ms=?, body=? WHERE city=? AND id=?",
                validAt.toEpochMilli(), document.toString(), city, id.toString()) == 0) throw missing();
        outbox.enqueue(eventType, city, change(city,id,"updated"));
        return document;
    }

    @Transactional
    public void delete(String code, UUID id) {
        String city = city(code);
        if (db.update("DELETE FROM measurements WHERE city=? AND id=?", city, id.toString()) == 0) throw missing();
        outbox.enqueue(eventType, city, change(city,id,"deleted"));
    }

    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }
}
