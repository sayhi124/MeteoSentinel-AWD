package tn.esprit.meteosentinel.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.meteosentinel.dto.EventRecordDTO;
import tn.esprit.meteosentinel.service.EventRecordService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/datahub/events")
public class EventRecordController {
    private final EventRecordService service;

    public EventRecordController(EventRecordService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventRecordDTO create(@Valid @RequestBody EventRecordDTO dto) {
        return service.create(dto);
    }

    @GetMapping
    public List<EventRecordDTO> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public EventRecordDTO findById(@PathVariable UUID id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public EventRecordDTO update(@PathVariable UUID id, @Valid @RequestBody EventRecordDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
