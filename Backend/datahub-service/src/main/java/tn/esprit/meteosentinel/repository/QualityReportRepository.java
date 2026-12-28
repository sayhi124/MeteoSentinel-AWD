package tn.esprit.meteosentinel.repository;

import tn.esprit.meteosentinel.model.QualityReport;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QualityReportRepository {
    QualityReport save(QualityReport report);
    Optional<QualityReport> findById(UUID id);
    List<QualityReport> findAll();
    boolean deleteById(UUID id);
}
