package tn.esprit.meteosentinel.service.impl;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.dto.ActivityInput;
import tn.esprit.meteosentinel.repository.ActivityRepository;
import tn.esprit.meteosentinel.service.ActivityService;
@Service
public class ActivityServiceImpl implements ActivityService {
 private final ActivityRepository repository;private final tn.esprit.meteosentinel.service.RecommendationService recommendations;
 public ActivityServiceImpl(ActivityRepository repository,tn.esprit.meteosentinel.service.RecommendationService recommendations){this.repository=repository;this.recommendations=recommendations;}
 @Override public Activity create(ActivityInput input){return repository.create(input);}
 @Override public Activity get(UUID id){return repository.get(id);}
 @Override public Map<String,Object> list(int limit,UUID offset){return repository.list(limit,offset);}
 @Override public Activity update(UUID id,ActivityInput input){return repository.update(id,input);}
 @Override public void delete(UUID id){repository.delete(id);}
}
