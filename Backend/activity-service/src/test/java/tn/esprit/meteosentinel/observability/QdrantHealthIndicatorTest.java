package tn.esprit.meteosentinel.observability;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Status;
import static org.junit.jupiter.api.Assertions.*;

class QdrantHealthIndicatorTest {
    private HttpServer server;
    private java.util.concurrent.ExecutorService executor;
    private URI start(int ready,int collections,AtomicReference<String> key)throws Exception{
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        executor=Executors.newCachedThreadPool();server.setExecutor(executor);
        server.createContext("/readyz",e->{e.sendResponseHeaders(ready,-1);e.close();});
        server.createContext("/collections",e->{key.set(e.getRequestHeaders().getFirst("api-key"));e.sendResponseHeaders(collections,-1);e.close();});
        server.start();return URI.create("http://127.0.0.1:"+server.getAddress().getPort());
    }
    @AfterEach void stop(){if(server!=null)server.stop(0);if(executor!=null)executor.shutdownNow();}
    @Test void checksReadinessAndAuthenticatedAccessWithoutLeakingKey()throws Exception{
        var key=new AtomicReference<String>();var indicator=new QdrantHealthIndicator(start(200,200,key),"test-secret",Duration.ofSeconds(1));
        var health=indicator.health();assertEquals(Status.UP,health.getStatus());assertEquals("test-secret",key.get());
        assertFalse(health.getDetails().toString().contains("test-secret"));
    }
    @Test void readinessFailureIsDownAndDoesNotQueryCollections()throws Exception{
        var key=new AtomicReference<String>();var health=new QdrantHealthIndicator(start(503,200,key),"secret",Duration.ofSeconds(1)).health();
        assertEquals(Status.DOWN,health.getStatus());assertNull(key.get());assertEquals("READINESS_HTTP_503",health.getDetails().get("reason"));
    }
    @Test void healthyProcessWithDeniedDatabaseAccessIsDown()throws Exception{
        var health=new QdrantHealthIndicator(start(200,401,new AtomicReference<>()),"wrong-secret",Duration.ofSeconds(1)).health();
        assertEquals(Status.DOWN,health.getStatus());assertEquals("COLLECTIONS_HTTP_401",health.getDetails().get("reason"));
        assertFalse(health.getDetails().toString().contains("wrong-secret"));
    }
    @Test void stoppedDatabaseIsDown()throws Exception{
        URI uri=start(200,200,new AtomicReference<>());server.stop(0);server=null;
        assertEquals(Status.DOWN,new QdrantHealthIndicator(uri,"",Duration.ofMillis(200)).health().getStatus());
    }
    @Test void refusesCredentialUrlsAndUnboundedTimeouts(){
        assertThrows(IllegalArgumentException.class,()->new QdrantHealthIndicator(URI.create("http://user:pass@localhost:6333"),"",Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,()->new QdrantHealthIndicator(URI.create("http://localhost:6333"),"",Duration.ofSeconds(11)));
    }
    @Test void timesOutASlowDependency()throws Exception{
        URI uri=start(200,200,new AtomicReference<>());server.removeContext("/readyz");
        server.createContext("/readyz",e->{try{Thread.sleep(1500);e.sendResponseHeaders(200,-1);}catch(Exception ignored){}finally{e.close();}});
        long before=System.nanoTime();var health=new QdrantHealthIndicator(uri,"",Duration.ofMillis(150)).health();
        assertEquals(Status.DOWN,health.getStatus());assertTrue(Duration.ofNanos(System.nanoTime()-before).toMillis()<1200);
    }
}
