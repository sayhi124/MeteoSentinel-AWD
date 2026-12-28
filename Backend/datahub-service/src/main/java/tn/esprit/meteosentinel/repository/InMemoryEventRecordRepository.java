package tn.esprit.meteosentinel.repository;

import org.springframework.stereotype.Repository;
import tn.esprit.meteosentinel.model.EventRecord;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryEventRecordRepository implements EventRecordRepository {
    private final ConcurrentMap<UUID, EventRecord> events = new ConcurrentHashMap<>();

    @Override
    public EventRecord save(EventRecord event) {
        events.put(event.eventId(), event);
        return event;
    }

    @Override
    public Optional<EventRecord> findById(UUID id) {
        return Optional.ofNullable(events.get(id));
    }

    @Override
    public List<EventRecord> findAll() {
        return events.values().stream()
            .sorted(Comparator.comparing(EventRecord::eventId))
            .toList();
    }

    @Override
    public boolean deleteById(UUID id) {
        return events.remove(id) != null;
    }
}
