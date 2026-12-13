package ec.com.erre.plantilla.infrastructure.in.messaging;

import ec.com.erre.plantilla.domain.port.EventHandler;
import ec.com.erre.plantilla.domain.port.ReceivedEvent;
import ec.com.erre.plantilla.infrastructure.messaging.EventEnvelope;
import ec.com.erre.plantilla.infrastructure.messaging.EventMapper;
import ec.com.erre.plantilla.infrastructure.out.persistence.ProcessedEventStore;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies an event once (ADR 0031, section 5): it is recorded as processed and handled in one
 * transaction. If the handler fails, both are undone and the event can be retried; if the event was
 * already applied, nothing happens.
 */
@Component
class IncomingEvents {

    private final ProcessedEventStore processed;
    private final EventMapper mapper;
    private final Clock clock;

    IncomingEvents(ProcessedEventStore processed, EventMapper mapper, Clock clock) {
        this.processed = processed;
        this.mapper = mapper;
        this.clock = clock;
    }

    /** Returns false if the event was already applied. */
    @Transactional
    public <T> boolean apply(EventEnvelope event, EventHandler<T> handler) {
        if (!processed.markProcessed(event.id(), event.type(), clock.instant())) {
            return false;
        }
        T data = mapper.json().treeToValue(event.data(), handler.dataType());
        handler.handle(new ReceivedEvent<>(event.id(), event.occurredAt(), data));
        return true;
    }
}
