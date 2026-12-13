package ec.com.erre.plantilla.application;

import ec.com.erre.plantilla.domain.port.EventPublisher;
import java.util.ArrayList;
import java.util.List;

/** Keeps the published events, so the tests of the use cases can check them without RabbitMQ. */
class RecordingEventPublisher implements EventPublisher {

    record Published(String type, int version, Object data) {}

    private final List<Published> published = new ArrayList<>();

    @Override
    public void publish(String type, int version, Object data) {
        published.add(new Published(type, version, data));
    }

    List<Published> published() {
        return List.copyOf(published);
    }
}
