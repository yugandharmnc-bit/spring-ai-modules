package com.example.incidentai.controller;

import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.response.IncidentAnalysisResult;
import com.example.incidentai.service.IncidentAnalysisService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {
    private final IncidentAnalysisService service;

    public IncidentController(IncidentAnalysisService service) { this.service = service; }

    @PostMapping("/analyze")
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentAnalysisResult analyze(@Valid @RequestBody IncidentRequest request,
                                          @RequestAttribute("correlationId") String correlationId) {
        return service.analyze(request, correlationId);
    }

    @GetMapping("/{incidentId}")
    public IncidentAnalysisResult get(@PathVariable String incidentId) {
        return service.get(incidentId);
    }
}
