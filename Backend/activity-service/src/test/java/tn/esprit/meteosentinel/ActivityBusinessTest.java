package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.dto.ActivityInput;
import tn.esprit.meteosentinel.repository.ActivityRepository;
import tn.esprit.meteosentinel.service.impl.WeatherAssessmentServiceImpl;
import tn.esprit.meteosentinel.client.*;
import tn.esprit.meteosentinel.messaging.FileOutbox;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ActivityBusinessTest {
 @TempDir Path directory;
 ActivityInput input(){return new ActivityInput("Running","Run outdoors",ActivityInput.Category.RUN,30,5.0,30.0,25.0,1.0,List.of("sport"));}
 Activity activity(){return new Activity(UUID.randomUUID(),input(),Instant.now(),Instant.now(),"NOT_INDEXED");}
 ObjectMapper mapper(){return new ObjectMapper().findAndRegisterModules();}
 @Test void rejectsMissingThresholdsAndInvertedTemperatureRange(){
  try(var factory=Validation.buildDefaultValidatorFactory()){
   var validator=factory.getValidator();assertTrue(validator.validate(input()).isEmpty());
   assertFalse(validator.validate(new ActivityInput("Run","Text",ActivityInput.Category.RUN,30,null,30.0,20.0,1.0,List.of())).isEmpty());
   assertFalse(validator.validate(new ActivityInput("Run","Text",ActivityInput.Category.RUN,30,35.0,10.0,20.0,1.0,List.of())).isEmpty());
  }
 }
 @Test void synchronousAssessmentUsesWeatherAndReportsExceededLimits(){
  var repo=mock(ActivityRepository.class);var weather=mock(WeatherClient.class);var a=activity();when(repo.get(a.id())).thenReturn(a);
  when(weather.current("TUNIS","Bearer test")).thenReturn(new WeatherReading("TUNIS",20.0,40.0,0.0,Instant.now(),Instant.now(),"test fixture","CURRENT"));
  var result=new WeatherAssessmentServiceImpl(repo,weather).assess(a.id(),"TUNIS","Bearer test");
  assertEquals(false,result.get("weatherCriteriaMet"));assertEquals(List.of("Wind above activity limit"),result.get("reasons"));verify(weather).current("TUNIS","Bearer test");
 }
 @Test void incompleteOrUnavailableWeatherNeverProducesPositiveAssessment(){
  var repo=mock(ActivityRepository.class);var weather=mock(WeatherClient.class);var a=activity();when(repo.get(a.id())).thenReturn(a);var controller=new WeatherAssessmentServiceImpl(repo,weather);
  when(weather.current("TUNIS",null)).thenReturn(new WeatherReading("TUNIS",null,0.0,0.0,Instant.now(),Instant.now(),"fixture","CURRENT"));
  assertEquals(503,assertThrows(ResponseStatusException.class,()->controller.assess(a.id(),"TUNIS",null)).getStatusCode().value());
  when(weather.current("TUNIS",null)).thenThrow(new RuntimeException("offline"));
  assertEquals(503,assertThrows(ResponseStatusException.class,()->controller.assess(a.id(),"TUNIS",null)).getStatusCode().value());
 }
 @Test void supportsSouthernGovernorateWithModelDataAndRejectsStaleCollection(){
  var repo=mock(ActivityRepository.class);var weather=mock(WeatherClient.class);var a=activity();when(repo.get(a.id())).thenReturn(a);
  var service=new WeatherAssessmentServiceImpl(repo,weather);
  when(weather.current("TATAOUINE",null)).thenReturn(new WeatherReading("TATAOUINE",20.0,10.0,0.0,Instant.now().minusSeconds(1200),Instant.now().minusSeconds(1200),"Open-Meteo","MODEL"));
  assertEquals(true,service.assess(a.id(),"TATAOUINE",null).get("weatherCriteriaMet"));
  when(weather.current("TATAOUINE",null)).thenReturn(new WeatherReading("TATAOUINE",20.0,10.0,0.0,Instant.now(),Instant.now().minusSeconds(10800),"Open-Meteo","MODEL"));
  assertEquals(503,assertThrows(ResponseStatusException.class,()->service.assess(a.id(),"TATAOUINE",null)).getStatusCode().value());
 }
 @Test void outboxSurvivesRestartDeduplicatesAndRetainsFailedDelivery(){
  var a=activity();var outbox=new FileOutbox(mapper(),directory.toString());var first=outbox.enqueue(a,"request-1");
  var restarted=new FileOutbox(mapper(),directory.toString());assertEquals(first.eventId(),restarted.enqueue(a,"request-1").eventId());
  assertEquals(409,assertThrows(ResponseStatusException.class,()->restarted.enqueue(activity(),"request-1")).getStatusCode().value());
  var claimed=restarted.claim();assertNotNull(claimed);assertNull(restarted.claim());restarted.complete(claimed,false);
  assertEquals("PENDING",restarted.get(first.eventId()).status());assertEquals(1,restarted.get(first.eventId()).attempts());
 }
}
