package ec.com.erre.plantilla.infrastructure.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class OutboxEventPublisherTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "inventory.item.changed",
                "inventory.item-cost.changed",
                "recipes.production.registered"
            })
    void aTypeIsServiceEntityAndFact(String type) {
        assertThat(OutboxEventPublisher.isValidType(type)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "inventory.item",
                "inventory.item.changed.again",
                "Inventory.item.changed",
                "inventory..changed",
                "inventory.-item.changed",
                "inventory.item-.changed",
                "inventory.item--cost.changed",
                "inventory.item_cost.changed",
                "inventory.item.changed2"
            })
    void anythingElseIsNotAType(String type) {
        assertThat(OutboxEventPublisher.isValidType(type)).isFalse();
    }
}
