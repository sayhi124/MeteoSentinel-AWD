package tn.esprit.meteosentinel;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles({"secure","integration"})
@AutoConfigureMockMvc
@SpringBootTest(properties={"eureka.client.enabled=false","events.poll-ms=600000",
        "spring.rabbitmq.listener.simple.auto-startup=false","spring.datasource.url=jdbc:h2:mem:profiles"})
class ProfileCrudTest {
    @Autowired MockMvc api;
    @MockitoBean JwtDecoder decoder;

    @Test void bindsTheCrudToTheAuthenticatedSubject() throws Exception {
        String path = "/api/users/me";
        String body = """
                {"locale":"fr","units":"METRIC","favoriteCity":"TUNIS"}
                """;
        for (String name : new String[]{"alice","bob"}) {
            when(decoder.decode(name)).thenReturn(Jwt.withTokenValue(name).header("alg","RS256").subject(name).build());
        }
        api.perform(get(path)).andExpect(status().isUnauthorized());
        api.perform(post(path).header("Authorization","Bearer alice").contentType("application/json").content(body))
                .andExpect(status().isCreated());
        api.perform(post(path).header("Authorization","Bearer alice").contentType("application/json").content(body))
                .andExpect(status().isConflict());
        api.perform(get(path).header("Authorization","Bearer bob")).andExpect(status().isNotFound());
        api.perform(put(path).header("Authorization","Bearer alice").contentType("application/json").content(body.replace("TUNIS","SFAX")))
                .andExpect(jsonPath("$.favoriteCity").value("SFAX"));
        api.perform(delete(path).header("Authorization","Bearer alice")).andExpect(status().isNoContent());
        api.perform(get(path).header("Authorization","Bearer alice")).andExpect(status().isNotFound());
    }
}
