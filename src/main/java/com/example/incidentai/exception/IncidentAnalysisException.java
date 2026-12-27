package com.example.incidentai.exception;

public class IncidentAnalysisException extends RuntimeException {
    public IncidentAnalysisException(String message) { super(message); }
    public IncidentAnalysisException(String message, Throwable cause) { super(message, cause); }
}
