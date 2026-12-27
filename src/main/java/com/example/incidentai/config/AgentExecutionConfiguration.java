package com.example.incidentai.config;

import java.util.Map;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AgentExecutionConfiguration {
    @Bean(name = "agentExecutor")
    ThreadPoolTaskExecutor agentExecutor(AgentProperties properties, TaskDecorator mdcTaskDecorator) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getExecutor().getCorePoolSize());
        executor.setMaxPoolSize(properties.getExecutor().getMaxPoolSize());
        executor.setQueueCapacity(properties.getExecutor().getQueueCapacity());
        executor.setThreadNamePrefix("incident-agent-");
        executor.setTaskDecorator(mdcTaskDecorator);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }

    @Bean
    TaskDecorator mdcTaskDecorator() {
        return task -> {
            Map<String, String> submittingContext = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> previousContext = MDC.getCopyOfContextMap();
                try {
                    if (submittingContext == null) MDC.clear();
                    else MDC.setContextMap(submittingContext);
                    task.run();
                } finally {
                    if (previousContext == null) MDC.clear();
                    else MDC.setContextMap(previousContext);
                }
            };
        };
    }
}
