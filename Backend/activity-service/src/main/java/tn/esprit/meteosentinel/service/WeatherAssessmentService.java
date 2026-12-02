package tn.esprit.meteosentinel.service;
import java.util.Map;
import java.util.UUID;
public interface WeatherAssessmentService {
 Map<String,Object> assess(UUID activityId,String city,String authorization);
}
