package com.example.incidentai.orchestrator;

import com.example.incidentai.config.AgentProperties;
import com.example.incidentai.model.response.AgentExecution;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.sql.SQLTransientException;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AgentRunner {
    private static final Logger log = LoggerFactory.getLogger(AgentRunner.class);
    private final AgentProperties properties;

    public AgentRunner(AgentProperties properties) { this.properties = properties; }

    public <T> AgentOutcome<T> run(String name, Supplier<T> operation) {
        long started = System.nanoTime();
        int maxAttempts = properties.getRetry().getMaxAttempts();
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                T value = operation.get();
                if (value == null) throw new IllegalStateException("Agent returned an empty structured result.");
                AgentExecution execution = new AgentExecution(name, "SUCCEEDED", elapsedMs(started), attempt, null);
                log.info("Agent completed name={} status={} attempt={} durationMs={}", name, execution.status(), attempt, execution.durationMs());
                return new AgentOutcome<>(value, execution);
            } catch (RuntimeException exception) {
                boolean retry = isTransient(exception) && attempt < maxAttempts;
                log.warn("Agent call failed name={} attempt={} retry={} exceptionType={}",
                        name, attempt, retry, exception.getClass().getSimpleName());
                if (retry) {
                    try {
                        long pause = properties.getRetry().getInitialBackoff().toMillis() * (1L << Math.min(attempt - 1, 5));
                        Thread.sleep(Math.min(pause, 10_000));
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return failed(name, started, attempt, interrupted);
                    }
                } else {
                    return failed(name, started, attempt, exception);
                }
            }
        }
        return failed(name, started, maxAttempts, new IllegalStateException("Retry loop ended unexpectedly."));
    }

    private <T> AgentOutcome<T> failed(String name, long started, int attempts, Throwable exception) {
        String error = "Agent failed after " + attempts + " attempt(s) (" + exception.getClass().getSimpleName() + ").";
        AgentExecution execution = new AgentExecution(name, "FAILED", elapsedMs(started), attempts, error);
        log.error("Agent failed name={} status={} attempts={} durationMs={} exceptionType={}",
                name, execution.status(), attempts, execution.durationMs(), exception.getClass().getSimpleName());
        return new AgentOutcome<T>(null, execution);
    }

    private long elapsedMs(long started) { return (System.nanoTime() - started) / 1_000_000; }

    private boolean isTransient(Throwable exception) {
        for (Throwable current = exception; current != null; current = current.getCause()) {
            if (current instanceof IOException || current instanceof SQLTransientException
                    || current instanceof SocketTimeoutException || current instanceof TimeoutException) return true;
            String type = current.getClass().getSimpleName();
            if (type.contains("RateLimit") || type.contains("InternalServer") || type.contains("ServiceUnavailable")
                    || type.contains("TooManyRequests") || type.contains("ResourceAccess") || type.contains("Timeout")) return true;
        }
        return false;
    }
}
