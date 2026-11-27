package tn.esprit.meteosentinel;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/** Authorization policy test; JWT decoding is mocked, not a claimed Keycloak end-to-end test. */
@ActiveProfiles({"discovery-lab","secure"})
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.cloud.config.enabled=false","eureka.client.enabled=false","spring.cloud.discovery.enabled=false",
    "eureka.instance.instance-id=activity-secure-test"
})
class ObservabilitySecurityIntegrationTest {
    @Autowired TestRestTemplate http;
    @MockitoBean JwtDecoder decoder;
    @BeforeEach void tokens(){
        when(decoder.decode("student-token")).thenReturn(token("student-token","profile"));
        when(decoder.decode("operator-token")).thenReturn(token("operator-token","observability"));
    }
    private Jwt token(String value,String scope){return Jwt.withTokenValue(value).header("alg","RS256")
            .subject("test-subject").issuedAt(Instant.now().minusSeconds(30)).expiresAt(Instant.now().plusSeconds(300)).claim("scope",scope).build();}
    private int get(String path,String token){var headers=new HttpHeaders();headers.setBearerAuth(token);return http.exchange(path,HttpMethod.GET,new HttpEntity<>(headers),Map.class).getStatusCode().value();}
    @Test void metricsRequireAnOperatorScope(){
        assertEquals(401,http.getForEntity("/actuator/metrics",Map.class).getStatusCode().value());
        assertEquals(403,get("/actuator/metrics","student-token"));
        assertEquals(200,get("/actuator/metrics","operator-token"));
    }
    @Test void loggerChangesCannotBeMadeByAnOrdinaryAuthenticatedUser(){
        String path="/actuator/loggers/tn.esprit.meteosentinel";
        var headers=new HttpHeaders();headers.setBearerAuth("student-token");
        assertEquals(403,http.exchange(path,HttpMethod.POST,new HttpEntity<>(Map.of("configuredLevel","DEBUG"),headers),String.class).getStatusCode().value());
        assertEquals(200,get(path,"operator-token"));
    }
    @Test void localDiscoveryAndEnvironmentAreNotAvailableInSecureMode(){
        assertEquals(501,get("/api/activities/discovery/instances","student-token"));
        assertEquals(404,get("/actuator/env","operator-token"));
    }
}
