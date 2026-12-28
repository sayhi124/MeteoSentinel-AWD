package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("integration")
class DataHubCrudIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void eventRecordsSupportCrudAndGenerateIds() throws Exception {
        String created = mockMvc.perform(post("/api/datahub/events")
                .contentType("application/json")
                .content("""
                    {"eventType":"WeatherUpdated","validAt":"2026-12-28T00:00:00Z"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.eventId").isNotEmpty())
            .andExpect(jsonPath("$.eventType").value("WeatherUpdated"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        UUID id = UUID.fromString(objectMapper.readTree(created).get("eventId").asText());

        mockMvc.perform(get("/api/datahub/events"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].eventId").isNotEmpty());
        mockMvc.perform(get("/api/datahub/events/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventId").value(id.toString()));

        mockMvc.perform(put("/api/datahub/events/{id}", id)
                .contentType("application/json")
                .content("""
                    {"eventType":"ForecastUpdated","validAt":"2026-12-28T01:00:00Z"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.eventId").value(id.toString()))
            .andExpect(jsonPath("$.eventType").value("ForecastUpdated"));

        mockMvc.perform(delete("/api/datahub/events/{id}", id))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/datahub/events/{id}", id))
            .andExpect(status().isNotFound());
    }

    @Test
    void qualityReportsSupportCrudAndRejectInvalidInput() throws Exception {
        String created = mockMvc.perform(post("/api/datahub/quality")
                .contentType("application/json")
                .content("""
                    {"checkCode":"payload-valid","result":"PASS"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.recordId").isNotEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();
        JsonNode response = objectMapper.readTree(created);
        UUID id = UUID.fromString(response.get("recordId").asText());

        mockMvc.perform(get("/api/datahub/quality"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].recordId").isNotEmpty());
        mockMvc.perform(get("/api/datahub/quality/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checkCode").value("payload-valid"));

        mockMvc.perform(put("/api/datahub/quality/{id}", id)
                .contentType("application/json")
                .content("""
                    {"checkCode":"payload-complete","result":"FAIL"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recordId").value(id.toString()))
            .andExpect(jsonPath("$.result").value("FAIL"));

        mockMvc.perform(delete("/api/datahub/quality/{id}", id))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/datahub/quality/{id}", id))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/datahub/quality")
                .contentType("application/json")
                .content("""
                    {"checkCode":" ","result":"PASS"}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void unknownDatahubEndpointsRemainNotImplemented() throws Exception {
        mockMvc.perform(get("/api/datahub/forecast-errors"))
            .andExpect(status().isNotImplemented());
    }
}
