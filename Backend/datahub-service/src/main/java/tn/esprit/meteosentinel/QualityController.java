package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.meteosentinel.model.CheckResult;

@RestController
@RequestMapping("/api/datahub")
public class QualityController {
    private final ClickHouseStore store;
    public QualityController(ClickHouseStore store) { this.store = store; }

    public record Report(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,64}") String city,
                         @NotBlank @Size(max=80) String checkCode, @NotNull CheckResult result) {
        Map<String,Object> parameters(UUID id) {
            return Map.of("id", id, "city", city.toUpperCase(Locale.ROOT), "code", checkCode, "result", result.name());
        }
    }

    @PostMapping("/quality")
    public ResponseEntity<JsonNode> create(@Valid @RequestBody Report report) {
        UUID id = UUID.randomUUID();
        store.write("INSERT INTO quality_reports VALUES ({id:UUID}, {city:String}, {code:String}, {result:String})", report.parameters(id));
        return ResponseEntity.created(URI.create("/api/datahub/quality/" + id)).body(get(id));
    }

    @GetMapping("/quality")
    public List<JsonNode> list(@RequestParam(required=false) String city) {
        if (city == null) return store.rows("SELECT * FROM quality_reports ORDER BY id", Map.of());
        return store.rows("SELECT * FROM quality_reports WHERE city={city:String} ORDER BY id", Map.of("city", city.toUpperCase(Locale.ROOT)));
    }

    @GetMapping("/quality/{id}")
    public JsonNode get(@PathVariable UUID id) {
        return store.rows("SELECT * FROM quality_reports WHERE id={id:UUID}", Map.of("id", id))
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/quality/{id}")
    public JsonNode update(@PathVariable UUID id, @Valid @RequestBody Report report) {
        get(id);
        store.write("ALTER TABLE quality_reports UPDATE city={city:String}, checkCode={code:String}, result={result:String} WHERE id={id:UUID} SETTINGS mutations_sync=1", report.parameters(id));
        return get(id);
    }

    @DeleteMapping("/quality/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        get(id);
        store.write("ALTER TABLE quality_reports DELETE WHERE id={id:UUID} SETTINGS mutations_sync=1", Map.of("id",id));
    }

    @GetMapping("/events")
    public List<JsonNode> recentEvents() {
        return store.rows("SELECT body FROM domain_events FINAL ORDER BY JSONExtractString(body, 'occurredAt') DESC LIMIT 100", Map.of())
                .stream().map(row -> store.json(row.path("body").asText())).toList();
    }
}
