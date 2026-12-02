package tn.esprit.meteosentinel.config;
import tn.esprit.meteosentinel.messaging.FileOutbox;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.TimeUnit;
import org.slf4j.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.*;
import org.springframework.amqp.rabbit.core.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;
@Configuration @EnableScheduling @ConditionalOnProperty(name="activity.messaging.enabled",havingValue="true")
public class ActivityMessagingConfiguration {
 public static final String EXCHANGE="meteo.events",QUEUE="datahub.activity.events",ROUTING="activity.published.v1";
 @Bean RabbitAdmin activityAdmin(ConnectionFactory connection){return new RabbitAdmin(connection);}
 @Bean Declarables activityTopology(){return new Declarables(new TopicExchange(EXCHANGE,true,false),new DirectExchange("meteo.activity.dlx",true,false),
  QueueBuilder.durable(QUEUE).deadLetterExchange("meteo.activity.dlx").deadLetterRoutingKey("activity.failed").build(),new Queue("datahub.activity.dlq",true),
  new Binding(QUEUE,Binding.DestinationType.QUEUE,EXCHANGE,ROUTING,null),new Binding("datahub.activity.dlq",Binding.DestinationType.QUEUE,"meteo.activity.dlx","activity.failed",null));}
 @Bean Relay activityRelay(FileOutbox outbox,RabbitTemplate template,ObjectMapper mapper){return new Relay(outbox,template,mapper);}
 public static class Relay {
  private static final Logger log=LoggerFactory.getLogger(Relay.class);
  private final FileOutbox outbox;private final RabbitTemplate rabbit;private final ObjectMapper mapper;
  public Relay(FileOutbox outbox,RabbitTemplate rabbit,ObjectMapper mapper){this.outbox=outbox;this.rabbit=rabbit;this.mapper=mapper;}
  @Scheduled(fixedDelayString="${activity.messaging.relay-delay-ms:2000}")
  public void deliver(){
   for(int i=0;i<10;i++){
    FileOutbox.Entry entry;
    try{entry=outbox.claim();}catch(Exception e){log.warn("activity_outbox_unavailable");return;}
    if(entry==null)return;boolean sent=false;
    try{
     var correlation=new CorrelationData(entry.eventId().toString());
     Message message=MessageBuilder.withBody(mapper.writeValueAsBytes(entry.envelope())).setContentType("application/json").setMessageId(entry.eventId().toString()).setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
     rabbit.send(EXCHANGE,ROUTING,message,correlation);
     sent=correlation.getFuture().get(4,TimeUnit.SECONDS).isAck()&&correlation.getReturned()==null;
    }catch(Exception e){log.warn("activity_publish_pending eventId={}",entry.eventId());}
    try{outbox.complete(entry,sent);}catch(Exception e){log.warn("activity_outbox_confirmation_pending eventId={}",entry.eventId());}
    if(!sent)return;
   }
  }
 }
}
