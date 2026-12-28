package tn.esprit.service_forecast;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@OpenAPIDefinition(info = @Info(title = "Forecast", version = "1.0"), servers = @Server(url = "/"))
@RequestMapping("/api/forecasts/{city}")
public class ForecastController {
    private static final Logger logger = LoggerFactory.getLogger(ForecastController.class);

    private final ForecastRunRepository repository;
    private final MongoTemplate mongoTemplate;

    public ForecastController(ForecastRunRepository repository, MongoTemplate mongoTemplate) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
    }

    @GetMapping
    @Operation(summary = "Consulter la prevision courante d'une ville")
    public ForecastRun current(@PathVariable String city) {
        String cityCode = validateCityCode(city);
        logger.debug("Consultation de la prevision courante pour {}", cityCode);
        return repository.findFirstByCityCodeAndDeletedNotOrderByIssuedAtDescIdDesc(cityCode, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/runs")
    @Operation(summary = "Consulter l'historique des previsions d'une ville")
    public List<ForecastRun> history(@PathVariable String city) {
        return repository.findByCityCodeAndDeletedNotOrderByIssuedAtDescIdDesc(validateCityCode(city), true);
    }

    @PostMapping("/runs")
    @Operation(summary = "Enregistrer une nouvelle version des previsions")
    public ResponseEntity<ForecastRun> create(@PathVariable String city, @Valid @RequestBody RunRequest request) {
        String cityCode = validateCityCode(city);
        ForecastRun run = repository.insert(new ForecastRun(UUID.randomUUID(), cityCode, request.issuedAt(), request.hours(),request.source()));
        return ResponseEntity.created(URI.create("/api/forecasts/" + cityCode + "/runs/" + run.id())).body(run);
    }

    @GetMapping("/runs/{id}")
    @Operation(summary = "Consulter une version par identifiant")
    public ForecastRun findRun(@PathVariable String city, @PathVariable UUID id) {
        String cityCode = validateCityCode(city);
        return repository.findById(id)
                .filter(run -> cityCode.equals(run.cityCode()) && !Boolean.TRUE.equals(run.deleted()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/runs/{id}")
    @Operation(summary = "Corriger une version existante")
    public ForecastRun update(@PathVariable String city, @PathVariable UUID id, @Valid @RequestBody RunRequest request) {
        Update changes = new Update().set("issuedAt", request.issuedAt()).set("hours", request.hours()).set("source",request.source()).push("pendingEvents",ForecastRun.PendingEvent.of("ForecastUpdated",request.issuedAt(),request.hours()));
        ForecastRun run = mongoTemplate.findAndModify(runQuery(city, id), changes,
                FindAndModifyOptions.options().returnNew(true), ForecastRun.class);
        if (run == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return run;
    }

    @DeleteMapping("/runs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une version")
    public void delete(@PathVariable String city, @PathVariable UUID id) {
        if (mongoTemplate.updateFirst(runQuery(city, id), new Update().set("deleted", true).push("pendingEvents",ForecastRun.PendingEvent.of("ForecastDeleted",java.time.Instant.now(),java.util.List.of())), ForecastRun.class).getMatchedCount() == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, QueryTimeoutException.class})
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public void databaseUnavailable() {
    }

    private Query runQuery(String city, UUID id) {
        return Query.query(Criteria.where("id").is(id).and("cityCode").is(validateCityCode(city)).and("deleted").ne(true));
    }

    public record RunRequest(@NotNull Instant issuedAt, @NotEmpty List<@NotNull @Valid ForecastHour> hours,
                             @jakarta.validation.constraints.Size(max=150) String source) {
    }

    private String validateCityCode(String city) {
        if (!city.matches("[a-zA-Z0-9]+(?:[-_][a-zA-Z0-9]+)*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code ville invalide");
        }
        return city.toUpperCase(Locale.ROOT);
    }
}
