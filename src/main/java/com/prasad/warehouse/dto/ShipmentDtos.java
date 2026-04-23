package com.prasad.warehouse.dto;

import com.prasad.warehouse.model.ShipmentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * Data Transfer Objects using Java 17 records.
 *
 * Records are:
 *  - Immutable by default
 *  - Auto-generate constructor, getters, equals, hashCode, toString
 *  - Perfect for API request/response objects
 *  - Zero boilerplate vs traditional POJOs
 */
public final class ShipmentDtos {

    /**
     * Request record for creating a new shipment.
     * Bean Validation annotations work seamlessly on record components.
     */
    public record CreateShipmentRequest(
        @NotBlank(message = "Tracking number must not be blank")
        String trackingNumber,

        @NotBlank(message = "Origin must not be blank")
        String origin,

        @NotBlank(message = "Destination must not be blank")
        String destination
    ) {}

    /**
     * Request record for status transitions.
     */
    public record UpdateStatusRequest(
        @NotNull(message = "Status must not be null")
        ShipmentStatus status
    ) {}

    /**
     * Response record — returned to API consumers.
     * Compact constructor validates invariants.
     */
    public record ShipmentResponse(
        Long id,
        String trackingNumber,
        String origin,
        String destination,
        ShipmentStatus status,
        String statusLabel,
        Instant createdAt,
        Instant updatedAt
    ) {
        // Compact constructor — Java 17 record validation
        public ShipmentResponse {
            if (id == null)             throw new IllegalArgumentException("id must not be null");
            if (trackingNumber == null) throw new IllegalArgumentException("trackingNumber must not be null");
        }
    }

    /**
     * Lightweight summary record for list endpoints.
     */
    public record ShipmentSummary(
        Long id,
        String trackingNumber,
        ShipmentStatus status,
        String statusLabel
    ) {}

    // Private constructor — utility class, not instantiable
    private ShipmentDtos() {}
}
