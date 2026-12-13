package ec.com.erre.plantilla.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * The common shape of every event on the wire (ADR 0031, section 3).
 *
 * @param id of the event: what the receiver uses to apply it only once
 * @param type {@code <service>.<entity>.<fact>}, also the routing key
 * @param version of the shape of {@code data}
 * @param occurredAt in UTC
 * @param business the installation that published it ({@code erre-dev})
 * @param data what the event carries
 */
public record EventEnvelope(
        UUID id, String type, int version, Instant occurredAt, String business, JsonNode data) {}
