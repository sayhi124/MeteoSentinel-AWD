package tn.esprit.meteosentinel.repository;

import org.springframework.stereotype.Repository;
import tn.esprit.meteosentinel.model.QualityReport;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryQualityReportRepository implements QualityReportRepository {
    private final ConcurrentMap<UUID, QualityReport> reports = new ConcurrentHashMap<>();

    @Override
    public QualityReport save(QualityReport report) {
        reports.put(report.recordId(), report);
        return report;
    }

    @Override
    public Optional<QualityReport> findById(UUID id) {
        return Optional.ofNullable(reports.get(id));
    }

    @Override
    public List<QualityReport> findAll() {
        return reports.values().stream()
            .sorted(Comparator.comparing(QualityReport::recordId))
            .toList();
    }

    @Override
    public boolean deleteById(UUID id) {
        return reports.remove(id) != null;
    }
}
