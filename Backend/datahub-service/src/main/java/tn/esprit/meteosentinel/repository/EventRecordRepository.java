package tn.esprit.meteosentinel.repository;

import tn.esprit.meteosentinel.model.EventRecord;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRecordRepository {
    EventRecord save(EventRecord event);
    Optional<EventRecord> findById(UUID id);
    List<EventRecord> findAll();
    boolean deleteById(UUID id);
}
