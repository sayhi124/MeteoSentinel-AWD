package tn.esprit.meteosentinel.repository;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@Repository
public class QdrantContextStore {
 private final URI base;private final String key;private final ObjectMapper mapper;
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
 private volatile boolean ready;
 private static final String COLLECTION="activity_context_v1";
 public QdrantContextStore(ObjectMapper mapper,@Value("${activity.qdrant.url}")URI base,@Value("${activity.qdrant.api-key:}")String key){this.mapper=mapper;this.base=base;this.key=key;}
 private JsonNode request(String method,String path,Object body){
  try{
   var builder=HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(60)).header("Content-Type","application/json");
   if(!key.isBlank())builder.header("api-key",key);
   var response=http.send(builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body))).build(),HttpResponse.BodyHandlers.ofString());
   if(response.statusCode()==404)return null;
   if(response.statusCode()==409&&method.equals("PUT")&&path.equals("/collections/"+COLLECTION))return mapper.createObjectNode();
   if(response.statusCode()!=200&&response.statusCode()!=201)throw new IllegalStateException();
   return mapper.readTree(response.body());
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Qdrant context interrupted");}
   catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Qdrant context unavailable");}
 }
 private synchronized void initialize(){if(ready)return;if(request("GET","/collections/"+COLLECTION,null)==null)request("PUT","/collections/"+COLLECTION,Map.of("vectors",Map.of()));ready=true;}
 private UUID id(String value){return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));}
 public JsonNode get(String name){initialize();var result=request("GET","/collections/"+COLLECTION+"/points/"+id(name),null);return result==null?null:result.path("result").path("payload").path("body");}
 public void put(String name,Object body){initialize();request("PUT","/collections/"+COLLECTION+"/points?wait=true",Map.of("points",List.of(Map.of("id",id(name).toString(),"vector",Map.of(),"payload",Map.of("key",name,"body",body)))));}
 public List<JsonNode> list(String prefix){
  initialize();List<JsonNode> items=new ArrayList<>();Object offset=null;
  do{
   Map<String,Object> query=new HashMap<>(Map.of("limit",100,"with_payload",true,"with_vector",false));if(offset!=null)query.put("offset",offset);
   var result=request("POST","/collections/"+COLLECTION+"/points/scroll",query).path("result");
   for(var point:result.path("points")){var payload=point.path("payload");if(payload.path("key").asText().startsWith(prefix))items.add(payload.path("body"));}
   var next=result.path("next_page_offset");offset=next.isNull()||next.isMissingNode()?null:next.asText();
  }while(offset!=null);
  return items;
 }
}
