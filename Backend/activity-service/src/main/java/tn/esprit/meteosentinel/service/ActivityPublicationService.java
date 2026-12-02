package tn.esprit.meteosentinel.service;
import java.util.UUID;
import tn.esprit.meteosentinel.messaging.FileOutbox;
public interface ActivityPublicationService {
 FileOutbox.Entry publish(UUID activityId,String idempotencyKey);
 FileOutbox.Entry getStatus(UUID eventId);
}
