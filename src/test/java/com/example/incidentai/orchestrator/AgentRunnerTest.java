package com.example.incidentai.orchestrator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import com.example.incidentai.config.AgentProperties;

class AgentRunnerTest {

    @Test
    void retriesTransientFailureAndTracksAttempts() {
        AgentProperties properties = new AgentProperties();
        properties.getRetry().setMaxAttempts(3);
        properties.getRetry().setInitialBackoff(java.time.Duration.ofMillis(1));
        AgentRunner runner = new AgentRunner(properties);
        AtomicInteger attempts = new AtomicInteger();

        AgentOutcome<String> outcome = runner.run("test-agent", () -> {
            if (attempts.incrementAndGet() == 1) throw new IllegalStateException("transient", new IOException("connection reset"));
            return "ok";
        });

        assertEquals("ok", outcome.value());
        assertEquals(2, outcome.execution().attempts());
        assertEquals("SUCCEEDED", outcome.execution().status());
    }

    @Test
    void doesNotRetryNonTransientFailureAndRecordsFailure() {
        AgentProperties properties = new AgentProperties();
        properties.getRetry().setMaxAttempts(3);
        AgentRunner runner = new AgentRunner(properties);
        AtomicInteger attempts = new AtomicInteger();

        AgentOutcome<String> outcome = runner.run("test-agent", () -> {
            attempts.incrementAndGet();
            throw new IllegalArgumentException("bad input");
        });

        assertNull(outcome.value());
        assertEquals(1, attempts.get());
        assertEquals("FAILED", outcome.execution().status());
        assertTrue(outcome.execution().error().contains("IllegalArgumentException"));
    }
}
