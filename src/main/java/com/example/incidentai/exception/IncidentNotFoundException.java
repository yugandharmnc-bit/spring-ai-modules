package com.example.incidentai.exception;

public class IncidentNotFoundException extends RuntimeException {
    public IncidentNotFoundException(String incidentId) { super("Incident analysis not found: " + incidentId); }
}
