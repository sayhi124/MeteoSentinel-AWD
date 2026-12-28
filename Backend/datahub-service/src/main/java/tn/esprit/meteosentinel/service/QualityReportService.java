package tn.esprit.meteosentinel.service;

import org.springframework.stereotype.Service;
import tn.esprit.meteosentinel.dto.QualityReportDTO;
import tn.esprit.meteosentinel.model.QualityReport;
import tn.esprit.meteosentinel.repository.QualityReportRepository;

import java.util.List;
import java.util.UUID;

@Service
public class QualityReportService {
    private final QualityReportRepository repository;

    public QualityReportService(QualityReportRepository repository) {
        this.repository = repository;
    }

    public QualityReportDTO create(QualityReportDTO dto) {
        UUID id = dto.recordId() == null ? UUID.randomUUID() : dto.recordId();
        return toDTO(repository.save(new QualityReport(id, dto.checkCode(), dto.result())));
    }

    public List<QualityReportDTO> findAll() {
        return repository.findAll().stream().map(this::toDTO).toList();
    }

    public QualityReportDTO findById(UUID id) {
        return toDTO(repository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("QualityReport", id)));
    }

    public QualityReportDTO update(UUID id, QualityReportDTO dto) {
        findById(id);
        return toDTO(repository.save(new QualityReport(id, dto.checkCode(), dto.result())));
    }

    public void delete(UUID id) {
        if (!repository.deleteById(id)) {
            throw new ResourceNotFoundException("QualityReport", id);
        }
    }

    private QualityReportDTO toDTO(QualityReport report) {
        return new QualityReportDTO(report.recordId(), report.checkCode(), report.result());
    }
}
