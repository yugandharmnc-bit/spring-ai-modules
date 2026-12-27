package com.example.incidentai.repository;

import com.example.incidentai.exception.IncidentNotFoundException;
import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.response.IncidentAnalysisResult;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IncidentAnalysisRepository {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public IncidentAnalysisRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void save(IncidentRequest request, IncidentAnalysisResult result) {
        String json;
        try {
            json = objectMapper.writeValueAsString(result);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize incident analysis for persistence.", exception);
        }
        jdbcTemplate.update("""
                INSERT INTO incident_analysis (incident_id, correlation_id, application_name, environment, severity, result_json)
                VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb))
                ON CONFLICT (incident_id) DO UPDATE SET
                    correlation_id = EXCLUDED.correlation_id,
                    application_name = EXCLUDED.application_name,
                    environment = EXCLUDED.environment,
                    severity = EXCLUDED.severity,
                    result_json = EXCLUDED.result_json,
                    created_at = CURRENT_TIMESTAMP
                """, request.incidentId(), result.correlationId(), request.applicationName(),
                request.environment().name(), request.severity().name(), json);
    }

    public IncidentAnalysisResult findByIncidentId(String incidentId) {
        Optional<String> json = jdbcTemplate.query("SELECT result_json::text FROM incident_analysis WHERE incident_id = ?",
                resultSet -> resultSet.next() ? Optional.ofNullable(resultSet.getString(1)) : Optional.empty(), incidentId);
        String stored = json.orElseThrow(() -> new IncidentNotFoundException(incidentId));
        try {
            return objectMapper.readValue(stored, IncidentAnalysisResult.class);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored incident analysis could not be read.", exception);
        }
    }
}
