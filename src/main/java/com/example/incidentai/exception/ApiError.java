package com.example.incidentai.exception;

import java.time.Instant;

public record ApiError(Instant timestamp, String correlationId, int status, String error, String message) {
}
