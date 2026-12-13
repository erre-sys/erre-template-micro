package ec.com.erre.plantilla.domain.port;

/**
 * Reacts to one type of event of another service (ADR 0031). Each event is handled once: a repeated
 * one is recognized by its id and skipped. The handling runs in the same transaction that records
 * the event as processed, so a failure leaves nothing half done.
 *
 * @param <T> the shape of the data of the event
 */
public interface EventHandler<T> {

    /** The type it handles, such as {@code inventory.item-cost.changed}. */
    String type();

    /** The class the data of the event is read into. Unknown fields are ignored. */
    Class<T> dataType();

    /** Throws to retry later; after the last retry the event goes to the queue of failed ones. */
    void handle(ReceivedEvent<T> event);
}
