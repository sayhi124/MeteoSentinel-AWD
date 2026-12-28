package tn.esprit.meteosentinel;

import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles({"integration","secure"})
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties="eureka.client.enabled=false")
class PublicAuthenticationSecurityTest {
 @LocalServerPort int port;
 private HttpResponse<String> request(String method,String path)throws Exception {
  return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path))
    .method(method,HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofString());
 }
 @Test void publicSessionCallbackAllowsSameOriginIframe()throws Exception {
  var callback=request("GET","/silent-sso.html");
  assertEquals(200,callback.statusCode());
  assertEquals("SAMEORIGIN",callback.headers().firstValue("X-Frame-Options").orElseThrow());
  assertTrue(callback.body().contains("postMessage"));
  assertEquals(200,request("GET","/auth/config").statusCode());
 }
 @Test void enablingPublicSessionCheckDoesNotExposeBusinessWrites()throws Exception {
  assertEquals(401,request("POST","/api/users/me").statusCode());
  assertEquals(401,request("POST","/api/weather/TUNIS/history").statusCode());
 }
}
