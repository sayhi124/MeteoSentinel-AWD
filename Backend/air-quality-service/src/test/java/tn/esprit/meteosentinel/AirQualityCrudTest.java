package tn.esprit.meteosentinel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles("integration")
@SpringBootTest(properties={"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "events.poll-ms=600000","spring.datasource.url=jdbc:h2:mem:measurements"})
@AutoConfigureMockMvc
class AirQualityCrudTest {
    @Autowired MockMvc api;
    @Autowired JdbcTemplate db;

    @Test void writesReadsValidatesAndQueuesChanges() throws Exception {
        String city = "/api/air-quality/TUNIS";
        String body = """
                {"validAt":"2026-12-20T10:00:00Z","source":"station","europeanAqi":12,"pm25":2,"pm10":4}
                """;
        api.perform(post(city + "/history").contentType("application/json").content("{}")).andExpect(status().isBadRequest());
        var created = api.perform(post(city + "/history").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String item = created.getHeader("Location");
        api.perform(get(city)).andExpect(jsonPath("$.cityCode").value("TUNIS"));
        api.perform(get(city + "/history")).andExpect(jsonPath("$[0].source").value("station"));
        api.perform(get(item.replace("TUNIS", "SFAX"))).andExpect(status().isNotFound());
        api.perform(put(item).contentType("application/json").content(body.replace("station", "updated")))
                .andExpect(jsonPath("$.source").value("updated"));
        api.perform(delete(item)).andExpect(status().isNoContent());
        api.perform(get(item)).andExpect(status().isNotFound());
        assertEquals(3, db.queryForObject("SELECT count(*) FROM event_outbox", Integer.class));
    }
}
