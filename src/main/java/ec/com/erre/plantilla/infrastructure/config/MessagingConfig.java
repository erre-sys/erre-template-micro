package ec.com.erre.plantilla.infrastructure.config;

import ec.com.erre.plantilla.infrastructure.messaging.EventMapper;
import ec.com.erre.plantilla.infrastructure.messaging.EventsProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Events between services (ADR 0031). The service declares no exchange or queue: Messaging Topology
 * Operator creates them, and a missing queue stops the service at start.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(EventsProperties.class)
class MessagingConfig {

    @Bean
    EventMapper eventMapper(JsonMapper jsonMapper) {
        return new EventMapper(
                jsonMapper
                        .rebuild()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build());
    }
}
