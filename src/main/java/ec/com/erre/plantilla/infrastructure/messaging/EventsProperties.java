package ec.com.erre.plantilla.infrastructure.messaging;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the events (ADR 0031), under {@code erre.events}.
 *
 * @param enabled sends the outbox and listens to the queue. Off, the events still wait in the
 *     outbox, so a service can record them before RabbitMQ exists
 * @param exchange where every event is published
 * @param queue the queue of this service; empty if it does not listen to anything
 * @param business the installation, written in every event
 * @param retryBackoff waits between attempts of a failing event; after the last one it goes to the
 *     queue of failed ones
 * @param relayBatchSize how many events of the outbox are sent per transaction
 * @param confirmTimeout how long to wait for RabbitMQ to confirm an event
 * @param retention how long a sent event stays in the outbox
 */
@ConfigurationProperties("erre.events")
public record EventsProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("erre.eventos") String exchange,
        @DefaultValue("") String queue,
        @DefaultValue("erre-dev") String business,
        @DefaultValue({"1s", "5s", "30s"}) List<Duration> retryBackoff,
        @DefaultValue("50") int relayBatchSize,
        @DefaultValue("5s") Duration confirmTimeout,
        @DefaultValue("7d") Duration retention) {}
