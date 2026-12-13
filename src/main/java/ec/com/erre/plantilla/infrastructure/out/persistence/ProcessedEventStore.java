package ec.com.erre.plantilla.infrastructure.out.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** The events of other services already applied (V2__events.sql). */
@Component
public class ProcessedEventStore {

    private final JdbcClient jdbc;

    ProcessedEventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Records the event as applied, inside the transaction that applies it. Returns false if it was
     * already applied.
     *
     * <p>It inserts first instead of asking first: if the same event arrives twice at the same
     * time, both would see it missing. With the id as primary key, the second insert waits for the
     * first transaction; if it commits, the second inserts nothing and returns false. If it rolls
     * back, the second goes on.
     */
    public boolean markProcessed(UUID eventId, String type, Instant at) {
        return jdbc.sql(
                                """
                                INSERT INTO processed_event (event_id, type, processed_at)
                                VALUES (:id, :type, :at)
                                ON CONFLICT (event_id) DO NOTHING
                                """)
                        .param("id", eventId)
                        .param("type", type)
                        .param("at", Timestamp.from(at))
                        .update()
                == 1;
    }
}
