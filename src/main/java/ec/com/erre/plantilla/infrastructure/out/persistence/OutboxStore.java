package ec.com.erre.plantilla.infrastructure.out.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** The outbox table (V2__events.sql). SQL instead of JPA: it needs SKIP LOCKED and JSONB. */
@Component
public class OutboxStore {

    private final JdbcClient jdbc;

    OutboxStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** An event waiting to be sent. {@code payload} is the whole envelope, as JSON. */
    public record Pending(UUID id, String type, String payload) {}

    /** Joins the transaction of the change that caused the event. */
    public void add(UUID id, String type, Instant occurredAt, String payload) {
        jdbc.sql(
                        """
                        INSERT INTO outbox (id, type, occurred_at, payload)
                        VALUES (:id, :type, :occurredAt, CAST(:payload AS JSONB))
                        """)
                .param("id", id)
                .param("type", type)
                .param("occurredAt", Timestamp.from(occurredAt))
                .param("payload", payload)
                .update();
    }

    /**
     * The next events to send, in the order they were recorded. Locked until the transaction ends;
     * another sender skips them instead of sending them twice (for when there is more than one
     * replica).
     */
    public List<Pending> nextPending(int limit) {
        return jdbc.sql(
                        """
                        SELECT id, type, payload::TEXT AS payload
                        FROM outbox
                        WHERE published_at IS NULL
                        ORDER BY position
                        LIMIT :limit
                        FOR UPDATE SKIP LOCKED
                        """)
                .param("limit", limit)
                .query((row, number) ->
                        new Pending(
                                row.getObject("id", UUID.class),
                                row.getString("type"),
                                row.getString("payload")))
                .list();
    }

    public void markPublished(UUID id, Instant at) {
        jdbc.sql("UPDATE outbox SET published_at = :at WHERE id = :id")
                .param("at", Timestamp.from(at))
                .param("id", id)
                .update();
    }

    /** Removes what was sent before {@code before}; what is still waiting is never removed. */
    public int deletePublishedBefore(Instant before) {
        return jdbc.sql("DELETE FROM outbox WHERE published_at < :before")
                .param("before", Timestamp.from(before))
                .update();
    }
}
