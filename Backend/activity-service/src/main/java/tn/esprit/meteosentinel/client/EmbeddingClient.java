package tn.esprit.meteosentinel.client;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
@Component
public class EmbeddingClient {
 private final URI url;private final ObjectMapper mapper;
 private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
 public EmbeddingClient(ObjectMapper mapper,@Value("${activity.semantic.url:http://127.0.0.1:8090}")URI url){this.mapper=mapper;this.url=url;}
 public List<Double> embed(String text){
  try{
   var req=HttpRequest.newBuilder(url.resolve("/embed")).timeout(Duration.ofSeconds(15)).header("Content-Type","application/json")
    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(Map.of("texts",List.of(text))))).build();
   var response=client.send(req,HttpResponse.BodyHandlers.ofString());
   if(response.statusCode()!=200)throw new IllegalStateException();
   var vector=mapper.readTree(response.body()).path("vectors").path(0);
   if(vector.size()!=384)throw new IllegalStateException();
   List<Double> result=new ArrayList<>();for(var value:vector){double number=value.asDouble(Double.NaN);if(!Double.isFinite(number))throw new IllegalStateException();result.add(number);}return result;
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Embedding worker interrupted");}
  catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Embedding worker unavailable; no synthetic vector generated");}
 }
}
