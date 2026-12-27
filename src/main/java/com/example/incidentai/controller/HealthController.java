package com.example.incidentai.controller;

import com.example.incidentai.model.response.HealthResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/health")
public class HealthController {
    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) { this.jdbcTemplate = jdbcTemplate; }

    @GetMapping
    public HealthResponse health() {
        Map<String, String> components = new LinkedHashMap<>();
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            components.put("postgresql", "UP");
            Integer vectorExtension = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM pg_extension WHERE extname = 'vector'", Integer.class);
            components.put("pgvector", vectorExtension != null && vectorExtension > 0 ? "UP" : "MISSING");
            String overall = components.get("pgvector").equals("UP") ? "UP" : "DEGRADED";
            return new HealthResponse(overall, Instant.now(), Map.copyOf(components));
        } catch (Exception exception) {
            components.putIfAbsent("postgresql", "DOWN");
            components.putIfAbsent("pgvector", "UNKNOWN");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Required database components are unavailable.");
        }
    }
}
