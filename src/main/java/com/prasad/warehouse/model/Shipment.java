package com.prasad.warehouse.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Shipment entity stored in the database.
 * Uses Java 17 features where applicable (records used for DTOs/events).
 */
@Entity
@Table(name = "shipments")
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String trackingNumber;

    @Column(nullable = false)
    private String origin;

    @Column(nullable = false)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShipmentStatus status;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant updatedAt;

    // Required by JPA
    protected Shipment() {}

    public Shipment(String trackingNumber, String origin, String destination) {
        this.trackingNumber = trackingNumber;
        this.origin = origin;
        this.destination = destination;
        this.status = ShipmentStatus.CREATED;
        this.createdAt = Instant.now();
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public Long getId()                    { return id; }
    public String getTrackingNumber()      { return trackingNumber; }
    public String getOrigin()              { return origin; }
    public String getDestination()         { return destination; }
    public ShipmentStatus getStatus()      { return status; }
    public Instant getCreatedAt()          { return createdAt; }
    public Instant getUpdatedAt()          { return updatedAt; }

    // ── Domain behaviour ─────────────────────────────────────────────────────

    public void transitionTo(ShipmentStatus newStatus) {
        if (!this.status.canTransitionTo(newStatus)) {
            throw new IllegalStateException(
                "Cannot transition shipment from %s to %s".formatted(this.status, newStatus)
            );
        }
        this.status = newStatus;
        this.updatedAt = Instant.now();
    }
}
