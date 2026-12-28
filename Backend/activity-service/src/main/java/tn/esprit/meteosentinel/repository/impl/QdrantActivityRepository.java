package tn.esprit.meteosentinel.repository.impl;

import tn.esprit.meteosentinel.model.Activity;
import tn.esprit.meteosentinel.dto.ActivityInput;
import tn.esprit.meteosentinel.repository.ActivityRepository;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/** Catalogue persisted in Qdrant payloads; no invented embeddings or in-memory fallback. */
@Repository
public class QdrantActivityRepository implements ActivityRepository {
 private final tn.esprit.meteosentinel.client.EmbeddingClient embeddings;private final boolean semanticEnabled;
 private final ObjectMapper mapper;private final HttpClient client;private final URI base;private final String key,collection;
 public QdrantActivityRepository(ObjectMapper mapper,@Value("${activity.qdrant.url}")URI base,@Value("${activity.qdrant.api-key:}")String key,
   @Value("${activity.qdrant.collection:activity_catalog_v1}")String collection,tn.esprit.meteosentinel.client.EmbeddingClient embeddings,@Value("${activity.semantic.enabled:false}")boolean semanticEnabled){
  if(base.getHost()==null||!Set.of("http","https").contains(base.getScheme())||base.getUserInfo()!=null||base.getQuery()!=null||base.getFragment()!=null)throw new IllegalArgumentException("Invalid Qdrant origin");
  if(!collection.matches("[a-zA-Z0-9_-]{1,64}"))throw new IllegalArgumentException("Invalid collection name");
  this.embeddings=embeddings;this.semanticEnabled=semanticEnabled;this.mapper=mapper;this.base=base;this.key=key;this.collection=collection;
  this.client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
 }
 private String path(){return "/collections/"+collection;}
 private JsonNode send(String method,String path,Object body,int... accepted){
  try{
   // Creating a collection initializes files on disk and can take longer than point operations.
   boolean initializingCollection=method.equals("PUT")&&path.equals(path());
   var builder=HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(initializingCollection?60:5)).header("Content-Type","application/json");
   if(!key.isBlank())builder.header("api-key",key);
   builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body)));
   var response=client.send(builder.build(),HttpResponse.BodyHandlers.ofString());
   if(response.statusCode()==404&&method.equals("GET"))return mapper.createObjectNode().put("missing",true);
   if(Arrays.stream(accepted).noneMatch(s->s==response.statusCode()))throw unavailable();
   return mapper.readTree(response.body());
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw unavailable();}
   catch(ResponseStatusException e){throw e;}catch(Exception e){throw unavailable();}
 }
 private ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Qdrant catalogue unavailable");}
 private synchronized void ensureCollection(){
  JsonNode current=send("GET",path(),null,200);
  if(current.path("missing").asBoolean()){
   send("PUT",path(),Map.of("vectors",Map.of("description",Map.of("size",384,"distance","Cosine"))),200,201,409);
   current=send("GET",path(),null,200);
  }
  JsonNode schema=current.path("result").path("config").path("params").path("vectors").path("description");
  if(schema.path("size").asInt()!=384||!schema.path("distance").asText().equalsIgnoreCase("Cosine"))throw unavailable();
 }
 public Activity create(ActivityInput input){ensureCollection();Map<String,Object> vectors=semanticEnabled?Map.of("description",embeddings.embed(input.name()+". "+input.description())):Map.of();Instant now=Instant.now();var a=new Activity(UUID.randomUUID(),input,now,now,semanticEnabled?"INDEXED":"NOT_INDEXED");
  var payload=mapper.convertValue(a,new com.fasterxml.jackson.core.type.TypeReference<Map<String,Object>>(){});
  // Named vectors can be absent until a real embedding model has produced them.
  send("PUT",path()+"/points?wait=true",Map.of("points",List.of(Map.of("id",a.id().toString(),"vector",vectors,"payload",payload))),200);
  return a;
 }
 public Activity get(UUID id){ensureCollection();JsonNode n=send("GET",path()+"/points/"+id+"?with_payload=true&with_vector=false",null,200);
  if(n.path("missing").asBoolean())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Activity not found");
  try{return mapper.treeToValue(n.path("result").path("payload"),Activity.class);}catch(Exception e){throw unavailable();}
 }
 public Map<String,Object> list(int limit,UUID offset){ensureCollection();Map<String,Object> request=new LinkedHashMap<>();request.put("limit",limit);request.put("with_payload",true);request.put("with_vector",false);if(offset!=null)request.put("offset",offset.toString());
  JsonNode result=send("POST",path()+"/points/scroll",request,200).path("result");List<Activity> items=new ArrayList<>();
  try{for(JsonNode p:result.path("points"))items.add(mapper.treeToValue(p.path("payload"),Activity.class));}catch(Exception e){throw unavailable();}
  Map<String,Object> response=new LinkedHashMap<>();response.put("items",items);response.put("nextOffset",result.path("next_page_offset").isNull()?null:result.path("next_page_offset").asText(null));return response;
 }
 public Activity update(UUID id,ActivityInput input){
  Activity previous=get(id);Map<String,Object> vectors=semanticEnabled?Map.of("description",embeddings.embed(input.name()+". "+input.description())):Map.of();
  var next=new Activity(id,input,previous.createdAt(),Instant.now(),semanticEnabled?"INDEXED":"NOT_INDEXED");
  send("PUT",path()+"/points?wait=true",Map.of("points",List.of(Map.of("id",id.toString(),"vector",vectors,"payload",next))),200);return next;
 }
 public List<Map<String,Object>> search(String text,int limit){
  if(!semanticEnabled)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Semantic worker not enabled");
  ensureCollection();JsonNode points=send("POST",path()+"/points/query",Map.of("query",embeddings.embed(text),"using","description","limit",limit,"with_payload",true),200).path("result").path("points");
  List<Map<String,Object>> matches=new ArrayList<>();
  for(JsonNode point:points){try{matches.add(Map.of("activity",mapper.treeToValue(point.path("payload"),Activity.class),"similarity",point.path("score").asDouble()));}catch(Exception e){throw unavailable();}}
  return matches;
 }
 public void delete(UUID id){get(id);send("POST",path()+"/points/delete?wait=true",Map.of("points",List.of(id.toString())),200);}
}
