package com.prasad.warehouse.event;

import com.prasad.warehouse.model.ShipmentStatus;
import java.time.Instant;

/**
 * Warehouse domain events modelled using Java 17 sealed interfaces + records.
 *
 * Sealed interfaces restrict which classes can implement them, enabling
 * exhaustive pattern matching at the call site — the compiler tells you
 * if you forget to handle a case. This is a key Java 17 feature.
 *
 * In production this would be published to Kafka topics.
 * Here we use an in-process event bus for demonstration.
 */
public sealed interface WarehouseEvent
        permits WarehouseEvent.ShipmentCreated,
                WarehouseEvent.ShipmentStatusChanged,
                WarehouseEvent.ShipmentCancelled {

    String trackingNumber();
    Instant occurredAt();

    /** Emitted when a new shipment is registered in the system. */
    record ShipmentCreated(
        String trackingNumber,
        String origin,
        String destination,
        Instant occurredAt
    ) implements WarehouseEvent {}

    /** Emitted on every status transition. */
    record ShipmentStatusChanged(
        String trackingNumber,
        ShipmentStatus previousStatus,
        ShipmentStatus newStatus,
        Instant occurredAt
    ) implements WarehouseEvent {}

    /** Emitted when a shipment is cancelled. */
    record ShipmentCancelled(
        String trackingNumber,
        String reason,
        Instant occurredAt
    ) implements WarehouseEvent {}

    /**
     * Java 17 pattern matching on sealed types.
     * This method shows how callers consume events exhaustively.
     */
    static String describe(WarehouseEvent event) {
        // Pattern matching switch — exhaustive because of sealed interface
        return switch (event) {
            case ShipmentCreated e ->
                "Shipment %s created: %s → %s".formatted(
                    e.trackingNumber(), e.origin(), e.destination());

            case ShipmentStatusChanged e ->
                "Shipment %s: %s → %s".formatted(
                    e.trackingNumber(), e.previousStatus(), e.newStatus());

            case ShipmentCancelled e ->
                "Shipment %s cancelled. Reason: %s".formatted(
                    e.trackingNumber(), e.reason());
        };
    }
}
