package tn.esprit.integration;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

/** Latest public source context in the receiving service's own database. */
public class SqlContextInbox {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    public SqlContextInbox(JdbcTemplate db,ObjectMapper mapper){this.db=db;this.mapper=mapper;}
    @RabbitListener(queues="${spring.application.name}.context")
    @Transactional
    public void receive(Message message)throws Exception {
        JsonNode event=mapper.readTree(message.getBody());
        UUID.fromString(event.required("eventId").asText());
        String source=event.required("producer").asText();
        String city=event.path("cityCode").asText("");
        long changed=java.time.Instant.parse(event.required("occurredAt").asText()).toEpochMilli();
        String key=source+":"+city;
        if(db.update("UPDATE context_messages SET body=?, changed_ms=? WHERE context_key=? AND changed_ms<=?",event.toString(),changed,key,changed)==0 && db.queryForObject("SELECT count(*) FROM context_messages WHERE context_key=?",Integer.class,key)==0){
            try{db.update("INSERT INTO context_messages(context_key,body,changed_ms) VALUES(?,?,?)",key,event.toString(),changed);}
            catch(DuplicateKeyException ignored){/* A newer context is already stored. */}
        }
    }
    public List<JsonNode> list(){
        return db.query("SELECT body FROM context_messages ORDER BY context_key",(row,n)->{
            try{return mapper.readTree(row.getString(1));}catch(Exception e){throw new IllegalStateException(e);}
        });
    }
}
