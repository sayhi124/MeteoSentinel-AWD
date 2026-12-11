package tn.esprit.meteosentinel.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.meteosentinel.dto.AirQualityRequest;
import tn.esprit.meteosentinel.dto.AirQualityResponse;
import tn.esprit.meteosentinel.service.AirQualityService;

@RestController
@RequestMapping("/api/air-quality")
@Profile("databases")
public class AirQualityController {

    private final AirQualityService service;

    public AirQualityController(AirQualityService service) {
        this.service = service;
    }

    @PostMapping("/snapshots")
    public ResponseEntity<AirQualityResponse> create(@Valid @RequestBody AirQualityRequest request) {
        AirQualityResponse created = service.create(request);
        return ResponseEntity.created(URI.create("/api/air-quality/snapshots/" + created.id())).body(created);
    }

    @GetMapping("/{cityCode}")
    public AirQualityResponse latest(@PathVariable String cityCode) {
        return service.latest(cityCode);
    }

    @GetMapping("/{cityCode}/history")
    public List<AirQualityResponse> history(@PathVariable String cityCode) {
        return service.history(cityCode);
    }

    @GetMapping("/snapshots/{id}")
    public AirQualityResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PutMapping("/snapshots/{id}")
    public AirQualityResponse update(@PathVariable UUID id, @Valid @RequestBody AirQualityRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/snapshots/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}