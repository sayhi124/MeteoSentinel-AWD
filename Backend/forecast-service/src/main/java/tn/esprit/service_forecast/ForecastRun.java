package tn.esprit.service_forecast;
import java.time.Instant;
import java.util.*;
import org.springframework.data.mongodb.core.mapping.*;
@Document("forecast_runs")
public record ForecastRun(@MongoId(FieldType.STRING) UUID id,String cityCode,Instant issuedAt,List<ForecastHour> hours,
 @com.fasterxml.jackson.annotation.JsonIgnore List<PendingEvent> pendingEvents,
 @com.fasterxml.jackson.annotation.JsonIgnore Boolean deleted,String source) {
 @org.springframework.data.annotation.PersistenceCreator public ForecastRun {}
 public ForecastRun(UUID id,String city,Instant issuedAt,List<ForecastHour> hours){this(id,city,issuedAt,hours,null);}
 public ForecastRun(UUID id,String city,Instant issuedAt,List<ForecastHour> hours,String source){this(id,city,issuedAt,hours,List.of(PendingEvent.of("ForecastUpdated",issuedAt,hours)),false,source);}
 public record PendingEvent(@Field(targetType=FieldType.STRING) UUID id,String type,Instant occurredAt,Instant issuedAt,List<ForecastHour> hours){
  public static PendingEvent of(String type,Instant issuedAt,List<ForecastHour> hours){return new PendingEvent(UUID.randomUUID(),type,Instant.now(),issuedAt,hours);}
 }
}
