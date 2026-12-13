package ec.com.erre.plantilla.infrastructure.out.messaging;

import ec.com.erre.plantilla.infrastructure.messaging.EventsProperties;
import ec.com.erre.plantilla.infrastructure.out.persistence.OutboxStore;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends the outbox to RabbitMQ (ADR 0031, section 4), in order, and marks each event as sent only
 * after RabbitMQ confirms it (publisher confirms). If RabbitMQ is down, the events wait in the
 * table and go out when it is back.
 *
 * <p>If the service stops between the confirm and the mark, the event goes out again: receivers
 * skip it by its id. Sending at least once is the guarantee; applying once is on the receiver.
 */
@Component
@ConditionalOnBooleanProperty("erre.events.enabled")
class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxStore outbox;
    private final RabbitTemplate rabbit;
    private final TransactionTemplate transaction;
    private final EventsProperties properties;
    private final Clock clock;

    OutboxRelay(
            OutboxStore outbox,
            RabbitTemplate rabbit,
            TransactionTemplate transaction,
            EventsProperties properties,
            Clock clock) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.transaction = transaction;
        this.properties = properties;
        this.clock = clock;
    }

    /** Every second, everything that is waiting, batch after batch. */
    @Scheduled(fixedDelayString = "${erre.events.relay-interval-ms:1000}")
    void sendPending() {
        boolean fullBatch = true;
        while (fullBatch) {
            Integer sent = transaction.execute(status -> sendBatch());
            fullBatch = sent != null && sent == properties.relayBatchSize();
        }
    }

    /** Returns how many were sent; stops at the first failure so the order is kept. */
    private int sendBatch() {
        int sent = 0;
        for (var event : outbox.nextPending(properties.relayBatchSize())) {
            try {
                send(event);
            } catch (RuntimeException | TimeoutException | ExecutionException error) {
                log.warn(
                        "Event {} ({}) not sent, it stays in the outbox",
                        event.id(),
                        event.type(),
                        error);
                break;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
            outbox.markPublished(event.id(), clock.instant());
            sent++;
        }
        return sent;
    }

    private void send(OutboxStore.Pending event)
            throws InterruptedException, ExecutionException, TimeoutException {
        Message message =
                MessageBuilder.withBody(event.payload().getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setContentEncoding(StandardCharsets.UTF_8.name())
                        .setMessageId(event.id().toString())
                        .setType(event.type())
                        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                        .build();
        var correlation = new CorrelationData(event.id().toString());
        rabbit.send(properties.exchange(), event.type(), message, correlation);
        var confirm =
                correlation
                        .getFuture()
                        .get(properties.confirmTimeout().toMillis(), TimeUnit.MILLISECONDS);
        if (!confirm.ack()) {
            throw new IllegalStateException("RabbitMQ did not take the event: " + confirm.reason());
        }
    }

    /** Every night: what was sent more than {@code erre.events.retention} ago (7 days). */
    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    void deleteOld() {
        int deleted =
                transaction.execute(status ->
                        outbox.deletePublishedBefore(
                                clock.instant().minus(properties.retention())));
        log.info("Removed {} sent events from the outbox", deleted);
    }
}
