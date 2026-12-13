package ec.com.erre.plantilla.infrastructure.in.messaging;

import static ec.com.erre.plantilla.infrastructure.in.messaging.EventsTestConfiguration.DLQ;
import static ec.com.erre.plantilla.infrastructure.in.messaging.EventsTestConfiguration.PROBE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import ec.com.erre.plantilla.application.NewNote;
import ec.com.erre.plantilla.application.NoteService;
import ec.com.erre.plantilla.domain.port.EventPublisher;
import ec.com.erre.plantilla.infrastructure.in.messaging.EventsTestConfiguration.NoteRequested;
import ec.com.erre.plantilla.infrastructure.in.messaging.EventsTestConfiguration.NoteRequestedHandler;
import ec.com.erre.plantilla.infrastructure.messaging.EventEnvelope;
import ec.com.erre.plantilla.infrastructure.messaging.EventMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Events end to end, against a real PostgreSQL and RabbitMQ (ADR 0031): what is published goes out
 * with its change, and what arrives is applied exactly once, even repeated, at the same time or
 * after a crash. What keeps failing ends in the DLQ with nothing applied.
 */
@Import(EventsTestConfiguration.class)
@SpringBootTest(
        properties = {
            "erre.events.enabled=true",
            "erre.events.queue=" + EventsTestConfiguration.QUEUE,
            "erre.events.retry-backoff=50ms,50ms,50ms",
            "erre.events.relay-interval-ms=100"
        })
class EventsTest {

    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final long RECEIVE_TIMEOUT_MILLIS = 15_000;

    @Autowired NoteService notes;
    @Autowired EventPublisher events;
    @Autowired IncomingEvents incoming;
    @Autowired NoteRequestedHandler handler;
    @Autowired EventMapper mapper;
    @Autowired RabbitTemplate rabbit;
    @Autowired TransactionTemplate transaction;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void noPause() {
        handler.pauseInside(0);
    }

    // --- Publishing -------------------------------------------------------------------------

    @Test
    void theEventGoesOutWithTheChangeThatCausedIt() {
        var note = notes.create(new NewNote("Con evento", null));

        var received = rabbit.receive(PROBE, RECEIVE_TIMEOUT_MILLIS);

        assertThat(received).isNotNull();
        var event = read(received);
        assertThat(event.type()).isEqualTo(NoteService.NOTE_CREATED);
        assertThat(event.version()).isEqualTo(1);
        assertThat(event.business()).isEqualTo("erre-dev");
        assertThat(event.data().get("noteId").asString()).isEqualTo(note.id().toString());
        assertThat(received.getMessageProperties().getMessageId()).isEqualTo(event.id().toString());
        await().atMost(WAIT).until(() -> isPublished(event.id()));
    }

    @Test
    void aChangeThatIsUndoneSendsNothing() {
        transaction.executeWithoutResult(status -> {
            events.publish("test.thing.happened", 1, Map.of("what", "nada"));
            status.setRollbackOnly();
        });

        assertThat(
                        jdbc.sql("SELECT count(*) FROM outbox WHERE type = 'test.thing.happened'")
                                .query(Long.class)
                                .single())
                .isZero();
    }

    @Test
    void anEventOutsideTheTransactionOfAChangeIsRefused() {
        assertThatThrownBy(() -> events.publish("test.thing.happened", 1, Map.of()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    // --- Receiving: exactly once -------------------------------------------------------------

    @Test
    void theSameEventTwiceIsAppliedOnce() {
        var noteId = UUID.randomUUID();
        var event = requested(noteId, "Dos veces");

        send(event);
        send(event);
        waitUntilTheQueueGotThisFar();

        assertThat(notesWithId(noteId)).isEqualTo(1);
        assertThat(handler.calls(noteId)).isEqualTo(1);
        assertThat(timesProcessed(event.id())).isEqualTo(1);
    }

    @Test
    void theSameEventAtTheSameTimeIsAppliedOnce() throws Exception {
        var noteId = UUID.randomUUID();
        var event = requested(noteId, "A la vez");
        // The first transaction stays open while the second one tries
        handler.pauseInside(300);
        var start = new CountDownLatch(1);
        Callable<Boolean> deliver =
                () -> {
                    start.await();
                    return incoming.apply(event, handler);
                };

        var results = new ArrayList<Boolean>();
        try (var threads = Executors.newFixedThreadPool(2)) {
            var first = threads.submit(deliver);
            var second = threads.submit(deliver);
            start.countDown();
            results.add(first.get());
            results.add(second.get());
        }

        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(notesWithId(noteId)).isEqualTo(1);
        assertThat(handler.calls(noteId)).isEqualTo(1);
    }

    @Test
    void anEventAppliedBeforeACrashIsNotAppliedAgainWhenRedelivered() {
        var noteId = UUID.randomUUID();
        var event = requested(noteId, "Antes de caer");
        // Applied and committed, but the service stopped before confirming it to RabbitMQ...
        assertThat(incoming.apply(event, handler)).isTrue();

        // ...so RabbitMQ delivers it again
        send(event);
        waitUntilTheQueueGotThisFar();

        assertThat(notesWithId(noteId)).isEqualTo(1);
        assertThat(handler.calls(noteId)).isEqualTo(1);
    }

    @Test
    void anEventThatKeepsFailingEndsInTheDlqWithNothingApplied() {
        var noteId = UUID.randomUUID();
        var event = requested(noteId, NoteRequestedHandler.FAIL);

        send(event);
        var failed = rabbit.receive(DLQ, RECEIVE_TIMEOUT_MILLIS);

        assertThat(failed).isNotNull();
        assertThat(read(failed).id()).isEqualTo(event.id());
        // The first attempt and its three retries
        assertThat(handler.calls(noteId)).isEqualTo(4);
        assertThat(notesWithId(noteId)).isZero();
        assertThat(timesProcessed(event.id())).isZero();
    }

    @Test
    void twoEventsThatAskForTheSameThingAreStoppedByTheRuleOfTheBusiness() {
        var noteId = UUID.randomUUID();
        var first = requested(noteId, "La misma tanda");
        var second = requested(noteId, "La misma tanda");

        send(first);
        send(second);
        var failed = rabbit.receive(DLQ, RECEIVE_TIMEOUT_MILLIS);

        assertThat(failed).isNotNull();
        assertThat(read(failed).id()).isEqualTo(second.id());
        assertThat(notesWithId(noteId)).isEqualTo(1);
        assertThat(timesProcessed(second.id())).isZero();
    }

    @Test
    void aMessageThatIsNotAnEventGoesStraightToTheDlq() {
        rabbit.send(
                "erre.eventos",
                NoteRequestedHandler.TYPE,
                MessageBuilder.withBody("no soy un evento".getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .build());

        var failed = rabbit.receive(DLQ, RECEIVE_TIMEOUT_MILLIS);

        assertThat(failed).isNotNull();
        assertThat(new String(failed.getBody(), StandardCharsets.UTF_8))
                .isEqualTo("no soy un evento");
    }

    // --- Helpers -------------------------------------------------------------------------------

    private EventEnvelope requested(UUID noteId, String title) {
        return new EventEnvelope(
                UUID.randomUUID(),
                NoteRequestedHandler.TYPE,
                1,
                Instant.now(),
                "erre-dev",
                mapper.json().valueToTree(new NoteRequested(noteId, title)));
    }

    private void send(EventEnvelope event) {
        rabbit.send(
                "erre.eventos",
                event.type(),
                MessageBuilder.withBody(mapper.json().writeValueAsBytes(event))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setMessageId(event.id().toString())
                        .build());
    }

    /**
     * The queue has one listener that takes the messages in order: once a new event sent after the
     * others is applied, the ones before it were handled too.
     */
    private void waitUntilTheQueueGotThisFar() {
        var marker = UUID.randomUUID();
        send(requested(marker, "Marca"));
        await().atMost(WAIT).until(() -> notesWithId(marker) == 1);
    }

    private EventEnvelope read(Message message) {
        return mapper.json().readValue(message.getBody(), EventEnvelope.class);
    }

    private long notesWithId(UUID id) {
        return jdbc.sql("SELECT count(*) FROM note WHERE id = :id")
                .param("id", id)
                .query(Long.class)
                .single();
    }

    private long timesProcessed(UUID eventId) {
        return jdbc.sql("SELECT count(*) FROM processed_event WHERE event_id = :id")
                .param("id", eventId)
                .query(Long.class)
                .single();
    }

    private boolean isPublished(UUID eventId) {
        return jdbc.sql("SELECT published_at IS NOT NULL FROM outbox WHERE id = :id")
                .param("id", eventId)
                .query(Boolean.class)
                .single();
    }
}
