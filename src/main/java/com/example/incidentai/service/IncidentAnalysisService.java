package com.example.incidentai.service;

import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.response.IncidentAnalysisResult;
import com.example.incidentai.orchestrator.IncidentOrchestrator;
import com.example.incidentai.repository.IncidentAnalysisRepository;
import org.springframework.stereotype.Service;

@Service
public class IncidentAnalysisService {
    private final IncidentOrchestrator orchestrator;
    private final IncidentAnalysisRepository repository;

    public IncidentAnalysisService(IncidentOrchestrator orchestrator, IncidentAnalysisRepository repository) {
        this.orchestrator = orchestrator;
        this.repository = repository;
    }

    public IncidentAnalysisResult analyze(IncidentRequest request, String correlationId) {
        IncidentAnalysisResult result = orchestrator.analyze(request, correlationId);
        repository.save(request, result);
        return result;
    }

    public IncidentAnalysisResult get(String incidentId) {
        return repository.findByIncidentId(incidentId);
    }
}
