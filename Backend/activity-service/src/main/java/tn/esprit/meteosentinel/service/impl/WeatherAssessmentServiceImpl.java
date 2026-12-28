package tn.esprit.meteosentinel.service.impl;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.repository.ActivityRepository;
import tn.esprit.meteosentinel.client.*;
import tn.esprit.meteosentinel.service.WeatherAssessmentService;
@Service
public class WeatherAssessmentServiceImpl implements WeatherAssessmentService {
 private final ActivityRepository repository;
 private final WeatherClient weather;
 public WeatherAssessmentServiceImpl(ActivityRepository repository,WeatherClient weather){this.repository=repository;this.weather=weather;}
 @Override public Map<String,Object> assess(UUID id,String city,String token){
  if(!Set.of("TUNIS","ARIANA","BEN_AROUS","MANOUBA","NABEUL","ZAGHOUAN","BIZERTE","BEJA","JENDOUBA","KEF","SILIANA","SOUSSE","MONASTIR","MAHDIA","SFAX","KAIROUAN","KASSERINE","SIDI_BOUZID","GABES","MEDENINE","TATAOUINE","GAFSA","TOZEUR","KEBILI").contains(city))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose one of the 24 Tunisian governorates");
  Activity activity=repository.get(id);WeatherReading w;
  try{w=weather.current(city,token);}catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Weather service unavailable; assessment not computed");}
  if(w==null||!city.equals(w.cityCode())||w.validAt()==null||w.fetchedAt()==null||w.validAt().isBefore(Instant.now().minus(Duration.ofHours(2)))||w.validAt().isAfter(Instant.now().plus(Duration.ofMinutes(15)))
    ||w.fetchedAt().isBefore(Instant.now().minus(Duration.ofHours(2)))||w.fetchedAt().isAfter(Instant.now().plusSeconds(60))
    ||w.source()==null||w.source().isBlank()||w.temperatureC()==null||w.windKmh()==null||w.precipitationMm()==null
    ||!Double.isFinite(w.temperatureC())||!Double.isFinite(w.windKmh())||!Double.isFinite(w.precipitationMm())||w.windKmh()<0||w.precipitationMm()<0)
   throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Weather response missing, stale or invalid");
  List<String> reasons=new ArrayList<>();var d=activity.details();
  if(w.temperatureC()<d.minTemperatureC()||w.temperatureC()>d.maxTemperatureC())reasons.add("Temperature outside activity limits");
  if(w.windKmh()>d.maxWindKmh())reasons.add("Wind above activity limit");
  if(w.precipitationMm()>d.maxRainMm())reasons.add("Rain above activity limit");
  return Map.of("activityId",id,"activityName",d.name(),"city",city,"weatherCriteriaMet",reasons.isEmpty(),"reasons",reasons,"weather",w,"assessmentScope","CURRENT_WEATHER_ONLY","limitations",List.of("Not a forecast window","Air quality and personal preferences not evaluated","Not a safety guarantee"));
 }
}
