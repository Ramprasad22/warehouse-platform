package com.prasad.warehouse.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-memory event publisher for demonstration and testing.
 *
 * Production swap: replace this bean with a KafkaEventPublisher that calls:
 *   kafkaTemplate.send("warehouse-events", event.trackingNumber(), event);
 *
 * Stores published events in-memory so tests can assert what was published.
 */
@Component
public class InMemoryEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(InMemoryEventPublisher.class);

    // Thread-safe list for test assertions
    private final List<WarehouseEvent> publishedEvents =
        Collections.synchronizedList(new ArrayList<>());

    @Override
    public void publish(WarehouseEvent event) {
        publishedEvents.add(event);
        // Uses Java 17 sealed interface pattern matching via WarehouseEvent.describe()
        log.info("[EVENT] {}", WarehouseEvent.describe(event));
    }

    /** Test utility: returns a snapshot of all published events. */
    public List<WarehouseEvent> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    /** Test utility: clears event history between tests. */
    public void clear() {
        publishedEvents.clear();
    }
}
