package tn.esprit.meteosentinel.service;
import java.util.Map;
import java.util.UUID;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.dto.ActivityInput;
public interface ActivityService {
 Activity create(ActivityInput input);
 Activity get(UUID id);
 Map<String,Object> list(int limit,UUID offset);
 Activity update(UUID id,ActivityInput input);
 void delete(UUID id);
}
