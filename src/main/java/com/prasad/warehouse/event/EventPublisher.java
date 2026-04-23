package com.prasad.warehouse.event;

/**
 * Event publisher abstraction.
 *
 * In production: implement with KafkaTemplate to publish to Kafka topics.
 * For this demo: in-memory implementation logs events.
 *
 * The interface boundary means swapping Kafka in is a one-class change.
 */
public interface EventPublisher {
    void publish(WarehouseEvent event);
}
