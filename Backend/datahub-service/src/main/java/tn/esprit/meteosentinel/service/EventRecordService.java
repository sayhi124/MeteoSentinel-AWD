package tn.esprit.meteosentinel.service;

import org.springframework.stereotype.Service;
import tn.esprit.meteosentinel.dto.EventRecordDTO;
import tn.esprit.meteosentinel.model.EventRecord;
import tn.esprit.meteosentinel.repository.EventRecordRepository;

import java.util.List;
import java.util.UUID;

@Service
public class EventRecordService {
    private final EventRecordRepository repository;

    public EventRecordService(EventRecordRepository repository) {
        this.repository = repository;
    }

    public EventRecordDTO create(EventRecordDTO dto) {
        UUID id = dto.eventId() == null ? UUID.randomUUID() : dto.eventId();
        return toDTO(repository.save(new EventRecord(id, dto.eventType(), dto.validAt())));
    }

    public List<EventRecordDTO> findAll() {
        return repository.findAll().stream().map(this::toDTO).toList();
    }

    public EventRecordDTO findById(UUID id) {
        return toDTO(repository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EventRecord", id)));
    }

    public EventRecordDTO update(UUID id, EventRecordDTO dto) {
        findById(id);
        return toDTO(repository.save(new EventRecord(id, dto.eventType(), dto.validAt())));
    }

    public void delete(UUID id) {
        if (!repository.deleteById(id)) {
            throw new ResourceNotFoundException("EventRecord", id);
        }
    }

    private EventRecordDTO toDTO(EventRecord event) {
        return new EventRecordDTO(event.eventId(), event.eventType(), event.validAt());
    }
}
