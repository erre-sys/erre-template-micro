package ec.com.erre.plantilla.domain.port;

import java.time.Instant;
import java.util.UUID;

/**
 * An event of another service, as a handler sees it.
 *
 * @param id of the event, the same in every delivery
 * @param occurredAt when it happened in the service that published it: a newer state must not be
 *     replaced by an older one that arrives late
 * @param data what the event carries
 */
public record ReceivedEvent<T>(UUID id, Instant occurredAt, T data) {}
