package tn.esprit.meteosentinel;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Repository
public class ClickHouseStore {
    private final URI base;
    private final String user, password;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private volatile boolean ready;

    public ClickHouseStore(ObjectMapper mapper, @Value("${DATABASE_URL:http://localhost:8123}") URI base,
                          @Value("${CLICKHOUSE_USER:datahub}") String user, @Value("${DATABASE_API_KEY:}") String password) {
        this.mapper = mapper;
        this.base = base;
        this.user = user;
        this.password = password;
    }

    private String execute(String sql, Map<String, ?> params, String body) {
        var url = UriComponentsBuilder.fromUri(base).queryParam("database", "datahub_db")
                .queryParam("wait_end_of_query", "1").queryParam("query", "{query}");
        Map<String,Object> values = new HashMap<>();
        values.put("query", sql);
        params.forEach((k,v) -> { url.queryParam("param_" + k, "{" + k + "}"); values.put(k,v); });
        var req = HttpRequest.newBuilder(url.encode().buildAndExpand(values).toUri()).timeout(Duration.ofSeconds(8))
                .header("X-ClickHouse-User", user).header("X-ClickHouse-Key", password)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
        try {
            var response = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ClickHouse query failed");
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ClickHouse interrupted");
        } catch (java.io.IOException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "ClickHouse unavailable");
        }
    }

    private synchronized void initialize() {
        if (ready) return;
        execute("CREATE TABLE IF NOT EXISTS quality_reports (id UUID, city String, checkCode String, result String) ENGINE=MergeTree ORDER BY id", Map.of(), "");
        execute("CREATE TABLE IF NOT EXISTS domain_events (id UUID, body String) ENGINE=ReplacingMergeTree ORDER BY id", Map.of(), "");
        ready = true;
    }

    public void write(String sql, Map<String,?> params) { initialize(); execute(sql, params, ""); }

    public void archive(UUID id, JsonNode event) {
        initialize();
        ObjectNode row = mapper.createObjectNode().put("id", id.toString()).put("body", event.toString());
        execute("INSERT INTO domain_events FORMAT JSONEachRow", Map.of(), row.toString() + "\n");
    }

    public List<JsonNode> rows(String sql, Map<String,?> params) {
        initialize();
        var lines = execute(sql + " FORMAT JSONEachRow", params, "").lines().toList();
        return lines.stream().map(this::json).toList();
    }

    public JsonNode json(String value) {
        try { return mapper.readTree(value); }
        catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException("Invalid stored JSON", e); }
    }
}
