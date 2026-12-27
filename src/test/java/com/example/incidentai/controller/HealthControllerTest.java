package com.example.incidentai.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class HealthControllerTest {
    @Test
    void reportsDatabaseAndPgvectorStatus() {
        JdbcTemplate jdbc = org.mockito.Mockito.mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT 1"), eq(Integer.class))).thenReturn(1);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM pg_extension WHERE extname = 'vector'"), eq(Integer.class))).thenReturn(1);

        var result = new HealthController(jdbc).health();

        assertEquals("UP", result.status());
        assertEquals("UP", result.components().get("postgresql"));
        assertEquals("UP", result.components().get("pgvector"));
    }
}
