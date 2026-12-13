package ec.com.erre.plantilla.infrastructure.in.messaging;

import ec.com.erre.plantilla.domain.port.EventHandler;
import ec.com.erre.plantilla.infrastructure.messaging.EventEnvelope;
import ec.com.erre.plantilla.infrastructure.messaging.EventMapper;
import ec.com.erre.plantilla.infrastructure.messaging.EventsProperties;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.ImmediateRequeueAmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

/**
 * Reads the queue of the service (ADR 0031, section 2) and gives each event to its handler.
 *
 * <ul>
 *   <li>Applied, or already applied before: the message is confirmed (ack).
 *   <li>The handler fails: it is retried after each wait of {@code erre.events.retry-backoff} (1 s,
 *       5 s and 30 s). After the last one, RabbitMQ moves it to {@code <queue>.dlq}: never lost,
 *       never dropped in silence.
 *   <li>It cannot be read as an event: straight to {@code <queue>.dlq}, retrying would not help.
 *   <li>No handler for its type: confirmed and logged; the bindings of the queue should not let it
 *       in.
 * </ul>
 */
@Component
@ConditionalOnExpression("${erre.events.enabled:false} and '${erre.events.queue:}' != ''")
class EventListener {

    private static final Logger log = LoggerFactory.getLogger(EventListener.class);

    private final IncomingEvents incoming;
    private final EventMapper mapper;
    private final List<Duration> backoff;
    private final Map<String, EventHandler<?>> handlers = new HashMap<>();

    EventListener(
            IncomingEvents incoming,
            EventMapper mapper,
            EventsProperties properties,
            ObjectProvider<EventHandler<?>> handlers) {
        this.incoming = incoming;
        this.mapper = mapper;
        this.backoff = List.copyOf(properties.retryBackoff());
        for (var handler : handlers.orderedStream().toList()) {
            var previous = this.handlers.putIfAbsent(handler.type(), handler);
            if (previous != null) {
                throw new IllegalStateException(
                        "Two handlers for the event type " + handler.type());
            }
        }
    }

    @RabbitListener(queues = "${erre.events.queue}")
    void onMessage(Message message) {
        EventEnvelope event;
        try {
            event = mapper.json().readValue(message.getBody(), EventEnvelope.class);
        } catch (JacksonException unreadable) {
            throw new AmqpRejectAndDontRequeueException("Not an event", unreadable);
        }
        if (event.id() == null || event.type() == null) {
            throw new AmqpRejectAndDontRequeueException("Event without id or type");
        }
        var handler = handlers.get(event.type());
        if (handler == null) {
            log.warn("No handler for event {} of type {}", event.id(), event.type());
            return;
        }
        applyWithRetries(event, handler);
    }

    private void applyWithRetries(EventEnvelope event, EventHandler<?> handler) {
        for (int attempt = 0; ; attempt++) {
            try {
                if (!incoming.apply(event, handler)) {
                    log.info("Event {} ({}) already applied", event.id(), event.type());
                }
                return;
            } catch (RuntimeException failure) {
                if (attempt >= backoff.size()) {
                    throw new AmqpRejectAndDontRequeueException(
                            "Event " + event.id() + " failed after its retries", failure);
                }
                log.warn(
                        "Event {} ({}) failed, retrying in {}",
                        event.id(),
                        event.type(),
                        backoff.get(attempt),
                        failure);
                pause(backoff.get(attempt));
            }
        }
    }

    /** Stopping the service in the middle of a wait: the event goes back to the queue, intact. */
    private static void pause(Duration wait) {
        try {
            Thread.sleep(wait);
        } catch (InterruptedException stopping) {
            Thread.currentThread().interrupt();
            throw new ImmediateRequeueAmqpException("Stopped while waiting to retry", stopping);
        }
    }
}
