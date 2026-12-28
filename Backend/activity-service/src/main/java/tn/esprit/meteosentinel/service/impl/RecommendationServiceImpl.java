package tn.esprit.meteosentinel.service.impl;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tn.esprit.integration.PeerClient;
import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.repository.*;
import tn.esprit.meteosentinel.repository.impl.QdrantActivityRepository;
import tn.esprit.meteosentinel.service.RecommendationService;
@Service
public class RecommendationServiceImpl implements RecommendationService {
 private final QdrantActivityRepository activities;private final QdrantContextStore contexts;private final PeerClient.Reads peers;private final ObjectMapper mapper;
 public RecommendationServiceImpl(QdrantActivityRepository activities,QdrantContextStore contexts,PeerClient.Reads peers,ObjectMapper mapper){this.activities=activities;this.contexts=contexts;this.peers=peers;this.mapper=mapper;}
 private void city(String city){if(!city.matches("[A-Za-z0-9_-]{1,64}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid city");}
 private JsonNode quality(String city,String bearer){return peers.get("air-quality-service","/api/air-quality/{city}",bearer,city);}
 @Override public Map<String,Object> slots(UUID id,String city,double maxAqi,String bearer){
  city(city);var a=activities.get(id);var forecast=peers.get("forecast-service","/api/forecasts/{city}",bearer,city);
  return assess(a,city.toUpperCase(Locale.ROOT),forecast.path("hours"),quality(city,bearer),maxAqi,"SYNCHRONOUS",forecast.path("issuedAt").asText());
 }
 @Override public Map<String,Object> recommend(String city,String query,int limit,double maxAqi,String bearer){
  city(city);List<Map<String,Object>> candidates=activities.search(query,limit);
  JsonNode forecast=peers.get("forecast-service","/api/forecasts/{city}",bearer,city),aq=quality(city,bearer);
  List<Map<String,Object>> result=new ArrayList<>();
  for(var match:candidates){var activity=(Activity)match.get("activity");Map<String,Object> item=new LinkedHashMap<>(assess(activity,city,forecast.path("hours"),aq,maxAqi,"SYNCHRONOUS",forecast.path("issuedAt").asText()));item.put("semanticSimilarity",match.get("similarity"));result.add(item);}
  return Map.of("city",city,"query",query,"items",result,"ranking","Semantic similarity; weather suitability assessed separately","maxAqi",maxAqi);
 }
 private Map<String,Object> assess(Activity activity,String city,JsonNode hours,JsonNode aq,double maxAqi,String mode,String issuedAt){
  var details=activity.details();List<Map<String,Object>> slots=new ArrayList<>();List<String> missing=new ArrayList<>();
  boolean airKnown=aq!=null&&aq.path("europeanAqi").isNumber();
  if(airKnown){try{airKnown=Instant.parse(aq.path("validAt").asText()).isAfter(Instant.now().minus(Duration.ofHours(3)));}catch(Exception e){airKnown=false;}}
  if(!airKnown)missing.add("Current air quality is missing or stale");
  boolean airMet=airKnown&&aq.path("europeanAqi").asDouble()<=maxAqi;
  List<JsonNode> ordered=new ArrayList<>();hours.forEach(ordered::add);ordered.sort(Comparator.comparing(h->h.path("validAt").asText()));
  int required=(details.durationMinutes()+59)/60;
  for(int i=0;i<ordered.size();i++){
   List<String> reasons=new ArrayList<>();boolean complete=airKnown;
   if(!airMet&&airKnown)reasons.add("Current air quality exceeds the selected threshold");
   if(i+required>ordered.size()){reasons.add("Insufficient forecast duration");complete=false;}
   Instant start;
   try{start=Instant.parse(ordered.get(i).path("validAt").asText());}catch(Exception e){continue;}
   if(start.isBefore(Instant.now().minusSeconds(300)))continue;
   for(int j=i;j<Math.min(i+required,ordered.size());j++){
    var hour=ordered.get(j);
    try{if(!Instant.parse(hour.path("validAt").asText()).equals(start.plus(Duration.ofHours(j-i)))){complete=false;reasons.add("Forecast has gaps");}}catch(Exception e){complete=false;}
    if(!hour.path("apparentC").isNumber()||!hour.path("rainMm").isNumber()||!hour.path("windKmh").isNumber()){complete=false;reasons.add("Temperature, rain or forecast wind is missing");continue;}
    double temperature=hour.path("apparentC").asDouble();
    if(temperature<details.minTemperatureC()||temperature>details.maxTemperatureC())reasons.add("Apparent temperature outside activity limits");
    if(hour.path("rainMm").asDouble()>details.maxRainMm())reasons.add("Rain above activity limit");
    if(hour.path("windKmh").asDouble()>details.maxWindKmh())reasons.add("Wind above activity limit");
   }
   slots.add(Map.of("startsAt",start,"endsAt",start.plusSeconds(details.durationMinutes()*60L),"criteriaMet",complete&&reasons.isEmpty()&&airMet,"complete",complete,"reasons",reasons.stream().distinct().toList()));
  }
  return Map.of("activity",activity,"city",city,"slots",slots,"mode",mode,"computedAt",Instant.now(),"forecastIssuedAt",issuedAt,"missingData",missing,"limitations",List.of("Threshold-based suitability, not a safety guarantee","Air quality is a current observation, not a forecast","Missing forecast wind produces an incomplete assessment"));
 }
 @Override public void refresh(String city){
  var forecasts=contexts.list("forecast:"+city+":").stream().filter(e->!e.path("eventType").asText().equals("ForecastDeleted")).sorted(Comparator.comparing((JsonNode e)->e.path("payload").path("issuedAt").asText()).reversed()).toList();
  JsonNode event=forecasts.isEmpty()?mapper.createObjectNode():forecasts.get(0);
  JsonNode aqEvent=contexts.get("air-quality-service:"+city);
  JsonNode aq=aqEvent==null||!aqEvent.path("payload").path("measurement").isObject()?null:aqEvent.path("payload").path("measurement");
  UUID offset=null;
  do{
   var page=activities.list(100,offset);
   for(Object item:(List<?>)page.get("items")){var activity=(Activity)item;var result=assess(activity,city,event.path("payload").path("hours"),aq,50,"ASYNCHRONOUS_CACHE",event.path("payload").path("issuedAt").asText());contexts.put("assessment:"+activity.id()+":"+city,result);}
   offset=page.get("nextOffset")==null?null:UUID.fromString(page.get("nextOffset").toString());
  }while(offset!=null);
 }
 @Override public void refreshAll(){contexts.list("forecast:").stream().map(e->e.path("cityCode").asText()).filter(s->!s.isBlank()).distinct().forEach(this::refresh);}
 @Override public JsonNode cached(UUID id,String city){
  var activity=activities.get(id);String normalized=city.toUpperCase(Locale.ROOT);String key="assessment:"+id+":"+normalized;JsonNode result=contexts.get(key);
  boolean stale=result==null;
  if(result!=null){
   try{stale=Instant.parse(result.path("computedAt").asText()).isBefore(Instant.now().minusSeconds(300))||!Instant.parse(result.path("activity").path("updatedAt").asText()).equals(activity.updatedAt());}catch(Exception e){stale=true;}
  }
  if(stale){
   var forecasts=contexts.list("forecast:"+normalized+":").stream().filter(e->!e.path("eventType").asText().equals("ForecastDeleted")).sorted(Comparator.comparing((JsonNode e)->e.path("payload").path("issuedAt").asText()).reversed()).toList();
   JsonNode event=forecasts.isEmpty()?mapper.createObjectNode():forecasts.get(0),aqEvent=contexts.get("air-quality-service:"+normalized);
   JsonNode aq=aqEvent==null||!aqEvent.path("payload").path("measurement").isObject()?null:aqEvent.path("payload").path("measurement");
   var computed=assess(activity,normalized,event.path("payload").path("hours"),aq,50,"ASYNCHRONOUS_CACHE",event.path("payload").path("issuedAt").asText());
   contexts.put(key,computed);result=mapper.valueToTree(computed);
  }
  return result;
 }
}
