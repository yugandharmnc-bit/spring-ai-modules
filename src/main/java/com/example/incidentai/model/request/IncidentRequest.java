package com.example.incidentai.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IncidentRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{1,128}") String incidentId,
        @NotBlank @Size(max = 128) String applicationName,
        @NotNull Environment environment,
        @NotNull Severity severity,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 12000) String applicationLogs,
        @Size(max = 12000) String databaseLogs) {
}
