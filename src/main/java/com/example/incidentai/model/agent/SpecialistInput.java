package com.example.incidentai.model.agent;

import com.example.incidentai.model.request.IncidentRequest;

public record SpecialistInput(IncidentRequest incident, SupervisorPlan plan) {
}
