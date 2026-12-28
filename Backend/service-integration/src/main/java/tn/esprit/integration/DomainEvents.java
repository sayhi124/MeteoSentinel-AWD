package tn.esprit.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class DomainEvents {
    public static final String EXCHANGE = "meteo.events";
    public static final String ARCHIVE = "datahub.domain.events";
    private static final String DEAD = "meteo.dead";
    private static final Logger log = LoggerFactory.getLogger(DomainEvents.class);
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<org.springframework.web.filter.OncePerRequestFilter> instanceIdentity(
            @Value("${eureka.instance.instance-id:${spring.application.name}:${server.port}}")String instance){
        var filter=new org.springframework.web.filter.OncePerRequestFilter(){
            @Override protected void doFilterInternal(jakarta.servlet.http.HttpServletRequest request,jakarta.servlet.http.HttpServletResponse response,jakarta.servlet.FilterChain chain)throws java.io.IOException,jakarta.servlet.ServletException{
                response.setHeader("X-Service-Instance",instance);chain.doFilter(request,response);
            }
        };
        return new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
    }

    public record Event(UUID eventId, String eventType, int schemaVersion, String producer,
                        Instant occurredAt, String correlationId, String cityCode, String dataVersion,
                        Map<String, Object> payload) {
        public static Event change(String producer, String type, String city, Map<String, Object> payload) {
            UUID id = UUID.randomUUID();
            return new Event(id, type, 1, producer, Instant.now(), id.toString(), city, "1", payload);
        }
    }

    @Bean
    public Publisher domainPublisher(ObjectMapper mapper, RabbitTemplate rabbit) {
        return new Publisher(mapper, rabbit);
    }

    public record Publisher(ObjectMapper mapper, RabbitTemplate rabbit) {
        public void publish(String routingKey, Event event) throws Exception {
            var confirmation = new CorrelationData();
            var message = MessageBuilder.withBody(mapper.writeValueAsBytes(event))
                    .setCorrelationId(event.correlationId()).setContentType("application/json").setMessageId(event.eventId().toString())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
            rabbit.send(EXCHANGE, routingKey, message, confirmation);
            if (!confirmation.getFuture().get(5, TimeUnit.SECONDS).isAck() || confirmation.getReturned() != null) {
                throw new IllegalStateException("Event not routed");
            }
        }
    }

    @Bean
    Declarables domainTopology() {
        var exchange = new TopicExchange(EXCHANGE, true, false);
        var dead = new DirectExchange(DEAD, true, false);
        var items = new java.util.ArrayList<Declarable>();
        items.add(exchange);
        items.add(dead);
        var activityDead = new DirectExchange("meteo.activity.dlx", true, false);
        var activity = QueueBuilder.durable("datahub.activity.events").deadLetterExchange(activityDead.getName())
                .deadLetterRoutingKey("activity.failed").build();
        var activityDlq = new Queue("datahub.activity.dlq", true);
        items.addAll(java.util.List.of(activityDead, activity, activityDlq,
                BindingBuilder.bind(activity).to(exchange).with("activity.published.v1"),
                BindingBuilder.bind(activityDlq).to(activityDead).with("activity.failed")));
        addQueue(items, exchange, dead, ARCHIVE, "domain.*");
        for (String name : new String[]{"activity", "weather", "forecast", "air-quality", "user"}) {
            String service = name + "-service";
            addQueue(items, exchange, dead, service + ".receipts", "receipt." + service);
        }
        addQueue(items,exchange,dead,"weather-service.context","domain.air-quality-service");
        addQueue(items,exchange,dead,"forecast-service.context","domain.weather-service");
        addQueue(items,exchange,dead,"air-quality-service.context","domain.forecast-service");
        addQueue(items,exchange,dead,"user-service.context","activity.published.v1");
        addQueue(items,exchange,dead,"activity-service.context","domain.forecast-service");
        for(String key:new String[]{"domain.weather-service","domain.air-quality-service"})
            items.add(new Binding("activity-service.context",Binding.DestinationType.QUEUE,EXCHANGE,key,null));
        return new Declarables(items);
    }

    private static void addQueue(java.util.List<Declarable> items, TopicExchange exchange,
                                 DirectExchange dead, String name, String key) {
        var queue = QueueBuilder.durable(name).withArgument("x-single-active-consumer",true).deadLetterExchange(DEAD).deadLetterRoutingKey(name).build();
        var quarantine = new Queue(name + ".dlq", true);
        items.addAll(java.util.List.of(queue, quarantine, BindingBuilder.bind(queue).to(exchange).with(key),
                BindingBuilder.bind(quarantine).to(dead).with(name)));
    }

    @Bean @ConditionalOnExpression("'${spring.application.name}' != 'datahub-service'")
    ReceiptListener receiptListener() { return new ReceiptListener(); }

    public static class ReceiptListener {
        @RabbitListener(queues = "${spring.application.name}.receipts")
        public void received(Message message) {
            log.info("DataHub archived event {}", message.getMessageProperties().getCorrelationId() == null
                    ? message.getMessageProperties().getMessageId() : message.getMessageProperties().getCorrelationId());
        }
    }
}
