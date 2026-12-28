package tn.esprit.service_forecast;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Document("forecast_runs")
public record ForecastRun(
        @MongoId(FieldType.STRING) UUID id,
        String cityCode,
        Instant issuedAt,
        List<ForecastHour> hours,
        @com.fasterxml.jackson.annotation.JsonIgnore Boolean pendingPublication,
        @com.fasterxml.jackson.annotation.JsonIgnore Boolean deleted) {

    @org.springframework.data.annotation.PersistenceCreator
    public ForecastRun {}

    public ForecastRun(UUID id, String cityCode, Instant issuedAt, List<ForecastHour> hours) {
        this(id, cityCode, issuedAt, hours, true, false);
    }
}
