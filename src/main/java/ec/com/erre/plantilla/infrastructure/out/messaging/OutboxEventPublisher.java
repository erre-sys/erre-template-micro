package ec.com.erre.plantilla.infrastructure.out.messaging;

import ec.com.erre.plantilla.domain.port.EventPublisher;
import ec.com.erre.plantilla.infrastructure.messaging.EventEnvelope;
import ec.com.erre.plantilla.infrastructure.messaging.EventMapper;
import ec.com.erre.plantilla.infrastructure.messaging.EventsProperties;
import ec.com.erre.plantilla.infrastructure.out.persistence.OutboxStore;
import java.time.Clock;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Stores the event in the outbox; {@link OutboxRelay} sends it. */
@Component
class OutboxEventPublisher implements EventPublisher {

    /** {@code <service>.<entity>.<fact>}: lower case words joined by dashes. */
    private static final Pattern TYPE = Pattern.compile("[a-z]+(-[a-z]+)*(\\.[a-z]+(-[a-z]+)*){2}");

    private final OutboxStore outbox;
    private final EventMapper mapper;
    private final EventsProperties properties;
    private final Clock clock;

    OutboxEventPublisher(
            OutboxStore outbox, EventMapper mapper, EventsProperties properties, Clock clock) {
        this.outbox = outbox;
        this.mapper = mapper;
        this.properties = properties;
        this.clock = clock;
    }

    /** MANDATORY: outside the transaction of a change, an event would be a promise nobody keeps. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(String type, int version, Object data) {
        if (type == null || !TYPE.matcher(type).matches()) {
            throw new IllegalArgumentException(
                    "Event type must be <service>.<entity>.<fact>: " + type);
        }
        if (version < 1) {
            throw new IllegalArgumentException("Event version starts at 1: " + version);
        }
        var envelope =
                new EventEnvelope(
                        UUID.randomUUID(),
                        type,
                        version,
                        clock.instant(),
                        properties.business(),
                        mapper.json().valueToTree(data));
        outbox.add(
                envelope.id(),
                type,
                envelope.occurredAt(),
                mapper.json().writeValueAsString(envelope));
    }
}
