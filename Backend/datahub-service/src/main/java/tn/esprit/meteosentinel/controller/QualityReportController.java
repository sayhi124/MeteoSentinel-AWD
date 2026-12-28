package tn.esprit.meteosentinel.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.meteosentinel.dto.QualityReportDTO;
import tn.esprit.meteosentinel.service.QualityReportService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/datahub/quality")
public class QualityReportController {
    private final QualityReportService service;

    public QualityReportController(QualityReportService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QualityReportDTO create(@Valid @RequestBody QualityReportDTO dto) {
        return service.create(dto);
    }

    @GetMapping
    public List<QualityReportDTO> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public QualityReportDTO findById(@PathVariable UUID id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public QualityReportDTO update(@PathVariable UUID id, @Valid @RequestBody QualityReportDTO dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
