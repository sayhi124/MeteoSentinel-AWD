package tn.esprit.meteosentinel.messaging;
import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;
import tn.esprit.meteosentinel.model.Activity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Durable delivery spool for the explicit publish operation, not an atomic Qdrant transaction. */
@Component @ConditionalOnProperty(name="activity.messaging.enabled",havingValue="true")
public class FileOutbox {
 public record Entry(UUID eventId,UUID activityId,JsonNode envelope,String status,int attempts,Instant nextAttemptAt){}
 private final Path directory;private final ObjectMapper mapper;
 public FileOutbox(ObjectMapper mapper,@Value("${activity.messaging.outbox-directory:./data/activity-outbox}")String directory){this.mapper=mapper;this.directory=Path.of(directory).toAbsolutePath().normalize();}
 private synchronized <T>T locked(Supplier<T> operation){
  try{Files.createDirectories(directory);try(var channel=FileChannel.open(directory.resolve("outbox.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);var lock=channel.lock()){return operation.get();}}
  catch(ResponseStatusException e){throw e;}catch(Exception e){throw unavailable();}
 }
 private ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Delivery spool unavailable");}
 private Path file(UUID id){return directory.resolve(id+".json");}
 private Entry read(UUID id){try{return mapper.readValue(Files.readAllBytes(file(id)),Entry.class);}catch(Exception e){throw unavailable();}}
 private void write(Entry entry){
  Path temporary=null;
  try{temporary=Files.createTempFile(directory,"event-",".tmp");byte[] bytes=mapper.writeValueAsBytes(entry);
   try(var channel=FileChannel.open(temporary,StandardOpenOption.WRITE)){var buffer=java.nio.ByteBuffer.wrap(bytes);while(buffer.hasRemaining())channel.write(buffer);channel.force(true);}
   try{Files.move(temporary,file(entry.eventId()),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
   catch(AtomicMoveNotSupportedException e){Files.move(temporary,file(entry.eventId()),StandardCopyOption.REPLACE_EXISTING);}
  }catch(Exception e){throw unavailable();}finally{if(temporary!=null)try{Files.deleteIfExists(temporary);}catch(IOException ignored){}}
 }
 public Entry enqueue(Activity activity,String key){
  if(key==null||!key.matches("[A-Za-z0-9._:-]{1,100}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Idempotency-Key is required, 1–100 simple characters");
  UUID id=UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
  return locked(()->{
   if(Files.exists(file(id))){Entry existing=read(id);if(!existing.activityId().equals(activity.id()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Idempotency key already belongs to another activity");return existing;}
   try(var files=Files.list(directory)){if(files.filter(p->p.toString().endsWith(".json")).count()>=10000)throw unavailable();}catch(IOException e){throw unavailable();}
   var envelope=mapper.valueToTree(Map.of("eventId",id,"eventType","ActivityPublished","schemaVersion",1,"producer","activity-service","occurredAt",Instant.now(),"correlationId",id.toString(),"cityCode","","dataVersion","1","payload",Map.of("activityId",activity.id(),"name",activity.details().name(),"category",activity.details().category(),"durationMinutes",activity.details().durationMinutes(),"tags",activity.details().tags())));
   Entry entry=new Entry(id,activity.id(),envelope,"PENDING",0,Instant.now());write(entry);return entry;
  });
 }
 public Entry get(UUID id){return locked(()->{if(!Files.exists(file(id)))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Publication not found");return read(id);});}
 public Entry claim(){return locked(()->{
  try(var files=Files.list(directory)){
   for(Path p:files.filter(f->f.getFileName().toString().matches("[0-9a-f-]{36}\\.json")).toList()){
    Entry e=read(UUID.fromString(p.getFileName().toString().substring(0,36)));
    if(!e.status().equals("SENT")&&!e.nextAttemptAt().isAfter(Instant.now())){
     Entry claim=new Entry(e.eventId(),e.activityId(),e.envelope(),"CLAIMED",e.attempts()+1,Instant.now().plusSeconds(30));write(claim);return claim;
    }
   }
   return null;
  }catch(IOException e){throw unavailable();}
 });}
 public void complete(Entry claim,boolean confirmed){locked(()->{
  Entry e=read(claim.eventId());if(e.attempts()!=claim.attempts()||!e.status().equals("CLAIMED"))return null;
  write(new Entry(e.eventId(),e.activityId(),e.envelope(),confirmed?"SENT":"PENDING",e.attempts(),Instant.now().plusSeconds(confirmed?0:Math.min(60,1L<<Math.min(6,e.attempts())))));return null;
 });}
}
