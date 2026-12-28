package tn.esprit.meteosentinel.service;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
public interface RecommendationService {
 Map<String,Object> recommend(String city,String query,int limit,double maxAqi,String bearer);
 Map<String,Object> slots(UUID id,String city,double maxAqi,String bearer);
 void refresh(String city);
 void refreshAll();
 JsonNode cached(UUID id,String city);
}
