package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Bean;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import tn.esprit.integration.*;

@RestController
@RequestMapping("/api/weather/{city}")
public class WeatherController {
    private final MeasurementStore store;

    public WeatherController(MeasurementStore store) { this.store = store; }

    @Bean
    static MeasurementStore measurements(JdbcTemplate db, ObjectMapper mapper, SqlOutbox outbox) {
        return new MeasurementStore(db, mapper, outbox, "WeatherUpdated");
    }

    public record Input(@NotNull Instant validAt, @NotBlank @Size(max=150) String source,
                        @NotNull Double temperatureC, @NotNull @PositiveOrZero Double windKmh,
                        @NotNull @PositiveOrZero Double precipitationMm,
                        @DecimalMin("0") @DecimalMax("100") Double humidityPct) {}

    @PostMapping("/history")
    public ResponseEntity<ObjectNode> create(@PathVariable String city, @Valid @RequestBody Input input) {
        UUID id = UUID.randomUUID();
        var saved = store.create(city, id, input.validAt(), input);
        return ResponseEntity.created(URI.create("/api/weather/" + saved.get("cityCode").asText() + "/history/" + id)).body(saved);
    }

    @GetMapping
    public ObjectNode current(@PathVariable String city) { return store.current(city); }

    @GetMapping("/history")
    public List<ObjectNode> history(@PathVariable String city) { return store.history(city); }

    @GetMapping("/history/{id}")
    public ObjectNode get(@PathVariable String city, @PathVariable UUID id) { return store.get(city, id); }

    @PutMapping("/history/{id}")
    public ObjectNode update(@PathVariable String city, @PathVariable UUID id, @Valid @RequestBody Input input) {
        return store.update(city, id, input.validAt(), input);
    }

    @DeleteMapping("/history/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String city, @PathVariable UUID id) { store.delete(city, id); }
}
