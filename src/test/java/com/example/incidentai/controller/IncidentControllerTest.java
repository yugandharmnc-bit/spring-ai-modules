package com.example.incidentai.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.example.incidentai.model.agent.IncidentReport;
import com.example.incidentai.model.agent.ValidationResult;
import com.example.incidentai.model.response.IncidentAnalysisResult;
import com.example.incidentai.service.IncidentAnalysisService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class IncidentControllerTest {
    private IncidentAnalysisService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = org.mockito.Mockito.mock(IncidentAnalysisService.class);
        mvc = MockMvcBuilders.standaloneSetup(new IncidentController(service)).build();
    }

    @Test
    void analyzeReturnsCreatedStructuredResponseAndCorrelationHeader() throws Exception {
        IncidentReport report = new IncidentReport("INC-22", "DB connections timed out", null, null, null,
                new ValidationResult(true, List.of(), List.of(), List.of(), List.of()), "Possible pool exhaustion",
                List.of("Review pool metrics"), List.of(), List.of(), 0.65);
        IncidentAnalysisResult result = new IncidentAnalysisResult("corr-22", Instant.parse("2026-01-01T00:00:00Z"),
                400, report, List.of());
        when(service.analyze(any(), eq("corr-22"))).thenReturn(result);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/incidents/analyze")
                        .requestAttr("correlationId", "corr-22")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"incidentId":"INC-22","applicationName":"checkout","environment":"PROD",
                                 "severity":"SEV2","description":"Requests time out","applicationLogs":"","databaseLogs":"pool wait timeout"}
                                """))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.correlationId").value("corr-22"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.report.incidentId").value("INC-22"));
        verify(service).analyze(any(), eq("corr-22"));
    }

    @Test
    void retrievesStoredIncidentReport() throws Exception {
        IncidentAnalysisResult result = new IncidentAnalysisResult("corr-1", Instant.parse("2026-01-01T00:00:00Z"), 10,
                new IncidentReport("INC-1", "stored", null, null, null, null, "unknown", List.of(), List.of(), List.of(), 0), List.of());
        when(service.get("INC-1")).thenReturn(result);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/incidents/INC-1"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.report.summary").value("stored"));
    }
}
