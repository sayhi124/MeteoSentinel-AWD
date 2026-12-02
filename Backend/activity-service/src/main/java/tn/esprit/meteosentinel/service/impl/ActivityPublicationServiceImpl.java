package tn.esprit.meteosentinel.service.impl;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import tn.esprit.meteosentinel.repository.ActivityRepository;
import tn.esprit.meteosentinel.messaging.FileOutbox;
import tn.esprit.meteosentinel.service.ActivityPublicationService;
@Service
@ConditionalOnProperty(name="activity.messaging.enabled",havingValue="true")
public class ActivityPublicationServiceImpl implements ActivityPublicationService {
 private final ActivityRepository repository;
 private final FileOutbox outbox;
 public ActivityPublicationServiceImpl(ActivityRepository repository,FileOutbox outbox){this.repository=repository;this.outbox=outbox;}
 @Override public FileOutbox.Entry publish(UUID activityId,String idempotencyKey){return outbox.enqueue(repository.get(activityId),idempotencyKey);}
 @Override public FileOutbox.Entry getStatus(UUID eventId){return outbox.get(eventId);}
}
