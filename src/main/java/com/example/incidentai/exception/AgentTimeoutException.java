package com.example.incidentai.exception;

public class AgentTimeoutException extends RuntimeException {
    public AgentTimeoutException(String message, Throwable cause) { super(message, cause); }
}
