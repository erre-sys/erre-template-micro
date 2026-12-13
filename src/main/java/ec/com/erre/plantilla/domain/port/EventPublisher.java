package ec.com.erre.plantilla.domain.port;

/**
 * Tells other services that something happened (ADR 0031). The event is stored with the change that
 * caused it, in the same transaction, and sent later: it is never lost and never sent for a change
 * that was undone.
 */
public interface EventPublisher {

    /**
     * Records an event. Must be called inside the transaction of the change; without one it fails.
     *
     * @param type {@code <service>.<entity>.<fact>} in English and past tense, such as {@code
     *     inventory.item-cost.changed}. It is also the routing key.
     * @param version of the shape of {@code data}: a breaking change publishes a new version.
     * @param data what the others need, so they do not have to call back: the new state, not only
     *     "something changed". Amounts and quantities as text ({@code "2.35"}).
     */
    void publish(String type, int version, Object data);
}
