package ec.com.erre.plantilla.infrastructure.in.messaging;

import ec.com.erre.plantilla.application.NoteService;
import ec.com.erre.plantilla.domain.port.EventHandler;
import ec.com.erre.plantilla.domain.port.ReceivedEvent;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A real PostgreSQL and RabbitMQ, the topology that Messaging Topology Operator creates in the
 * cluster (here declared by the test, the service never declares it) and a handler of a test event.
 */
@TestConfiguration(proxyBeanMethods = false)
class EventsTestConfiguration {

    static final String QUEUE = "plantilla";
    static final String DLQ = "plantilla.dlq";

    /** Receives what the service publishes, to check it. */
    static final String PROBE = "sonda";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18.1"));
    }

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitContainer() {
        return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.1"));
    }

    @Bean
    Declarables topology() {
        var events = new TopicExchange("erre.eventos");
        var failed = new DirectExchange("erre.eventos.fallidos");
        var queue =
                QueueBuilder.durable(QUEUE)
                        .quorum()
                        .deadLetterExchange(failed.getName())
                        .deadLetterRoutingKey(QUEUE)
                        .build();
        var dlq = QueueBuilder.durable(DLQ).quorum().build();
        var probe = QueueBuilder.durable(PROBE).build();
        return new Declarables(
                events,
                failed,
                queue,
                dlq,
                probe,
                BindingBuilder.bind(queue).to(events).with(NoteRequestedHandler.TYPE),
                BindingBuilder.bind(dlq).to(failed).with(QUEUE),
                BindingBuilder.bind(probe).to(events).with(NoteService.NOTE_CREATED));
    }

    @Bean
    NoteRequestedHandler noteRequestedHandler(JdbcClient jdbc) {
        return new NoteRequestedHandler(jdbc);
    }

    record NoteRequested(UUID noteId, String title) {}

    /**
     * Creates the note the event asks for, with a plain INSERT: a second note with the same id
     * breaks the primary key, like a business rule would (the same batch applied twice). With the
     * title "falla", it creates the note and then fails, to show that nothing stays applied.
     */
    static class NoteRequestedHandler implements EventHandler<NoteRequested> {

        static final String TYPE = "test.note.requested";
        static final String FAIL = "falla";

        private final JdbcClient jdbc;
        private final Map<UUID, AtomicInteger> calls = new ConcurrentHashMap<>();
        private volatile long pauseMillis;

        NoteRequestedHandler(JdbcClient jdbc) {
            this.jdbc = jdbc;
        }

        @Override
        public String type() {
            return TYPE;
        }

        @Override
        public Class<NoteRequested> dataType() {
            return NoteRequested.class;
        }

        @Override
        public void handle(ReceivedEvent<NoteRequested> event) {
            calls.computeIfAbsent(event.data().noteId(), id -> new AtomicInteger())
                    .incrementAndGet();
            jdbc.sql(
                            """
                            INSERT INTO note (id, title, created_by, created_at)
                            VALUES (:id, :title, 'test', :at)
                            """)
                    .param("id", event.data().noteId())
                    .param("title", event.data().title())
                    .param("at", Timestamp.from(Instant.now()))
                    .update();
            if (pauseMillis > 0) {
                try {
                    Thread.sleep(pauseMillis);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
            if (FAIL.equals(event.data().title())) {
                throw new IllegalStateException("The handler failed on purpose");
            }
        }

        /** How many times it ran for a note (each retry counts). */
        int calls(UUID noteId) {
            var count = calls.get(noteId);
            return count == null ? 0 : count.get();
        }

        /** Keeps the transaction open a while, so two deliveries overlap. */
        void pauseInside(long millis) {
            this.pauseMillis = millis;
        }
    }
}
