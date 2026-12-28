package tn.esprit.meteosentinel;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import tn.esprit.integration.PeerClient;
import tn.esprit.meteosentinel.dto.ActivityInput;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.repository.QdrantContextStore;
import tn.esprit.meteosentinel.repository.impl.QdrantActivityRepository;
import tn.esprit.meteosentinel.service.impl.RecommendationServiceImpl;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class RecommendationServiceTest {
 private final ObjectMapper mapper=new ObjectMapper().findAndRegisterModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
 private Map<String,Object> evaluate(Double wind,double aqi){
  var repository=mock(QdrantActivityRepository.class);var contexts=mock(QdrantContextStore.class);var peers=mock(PeerClient.Reads.class);
  var id=UUID.randomUUID();var input=new ActivityInput("Walk","Quiet walking",ActivityInput.Category.WALK,30,5.0,30.0,20.0,1.0,List.of());
  when(repository.get(id)).thenReturn(new Activity(id,input,Instant.now(),Instant.now(),"INDEXED"));
  Map<String,Object> hour=new HashMap<>(Map.of("validAt",Instant.now().plusSeconds(7200),"apparentC",20,"rainMm",0));if(wind!=null)hour.put("windKmh",wind);
  when(peers.get("forecast-service","/api/forecasts/{city}",null,"TUNIS")).thenReturn(mapper.valueToTree(Map.of("issuedAt",Instant.now(),"hours",List.of(hour))));
  when(peers.get("air-quality-service","/api/air-quality/{city}",null,"TUNIS")).thenReturn(mapper.valueToTree(Map.of("validAt",Instant.now(),"europeanAqi",aqi)));
  return new RecommendationServiceImpl(repository,contexts,peers,mapper).slots(id,"TUNIS",50,null);
 }
 private Map<?,?> first(Map<String,Object> result){return (Map<?,?>)((List<?>)result.get("slots")).get(0);}
 @Test void acceptsForecastWithinAllThresholds(){assertEquals(true,first(evaluate(5.0,20)).get("criteriaMet"));}
 @Test void rejectsExcessiveWind(){var result=first(evaluate(40.0,20));assertEquals(false,result.get("criteriaMet"));assertTrue(result.get("reasons").toString().contains("Wind"));}
 @Test void missingWindIsIncompleteInsteadOfAssumedCalm(){var result=first(evaluate(null,20));assertEquals(false,result.get("complete"));assertEquals(false,result.get("criteriaMet"));}
 @Test void rejectsAirAboveTheUsersThreshold(){assertEquals(false,first(evaluate(5.0,100)).get("criteriaMet"));}
 @Test void deletionWithAnOlderRemainingAirMeasurementKeepsTheAssessmentComplete(){
  var repository=mock(QdrantActivityRepository.class);var contexts=mock(QdrantContextStore.class);var peers=mock(PeerClient.Reads.class);
  var id=UUID.randomUUID();var activity=new Activity(id,new ActivityInput("Walk","Calm",ActivityInput.Category.WALK,30,5.0,30.0,20.0,1.0,List.of()),Instant.now(),Instant.now(),"INDEXED");
  when(repository.get(id)).thenReturn(activity);
  var hour=Map.of("validAt",Instant.now().plusSeconds(7200),"apparentC",20,"rainMm",0,"windKmh",5);
  when(contexts.list("forecast:TUNIS:")).thenReturn(List.of(mapper.valueToTree(Map.of("eventType","ForecastUpdated","payload",Map.of("issuedAt",Instant.now(),"hours",List.of(hour))))));
  when(contexts.get("air-quality-service:TUNIS")).thenReturn(mapper.valueToTree(Map.of("payload",Map.of("operation","deleted","currentAvailable",true,"measurement",Map.of("europeanAqi",20,"validAt",Instant.now())))));
  var result=new RecommendationServiceImpl(repository,contexts,peers,mapper).cached(id,"TUNIS");
  assertTrue(result.path("slots").get(0).path("criteriaMet").asBoolean());
 }
}
