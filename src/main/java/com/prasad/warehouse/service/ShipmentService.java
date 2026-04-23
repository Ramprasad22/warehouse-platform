package com.prasad.warehouse.service;

import com.prasad.warehouse.dto.ShipmentDtos.*;
import com.prasad.warehouse.event.EventPublisher;
import com.prasad.warehouse.event.WarehouseEvent;
import com.prasad.warehouse.exception.DuplicateTrackingNumberException;
import com.prasad.warehouse.exception.ShipmentNotFoundException;
import com.prasad.warehouse.model.Shipment;
import com.prasad.warehouse.model.ShipmentStatus;
import com.prasad.warehouse.repository.ShipmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Shipment service — core business logic layer.
 *
 * Demonstrates:
 *  - Clean separation of concerns (controller delegates here, service owns logic)
 *  - Transactional boundaries
 *  - Event publishing on state changes (Kafka-ready pattern)
 *  - Java 17: records, pattern matching, text blocks, var
 *  - Guard clauses over nested ifs
 */
@Service
@Transactional(readOnly = true)
public class ShipmentService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentService.class);

    private final ShipmentRepository repository;
    private final EventPublisher eventPublisher;

    public ShipmentService(ShipmentRepository repository, EventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    // ── Create ───────────────────────────────────────────────────────────────

    @Transactional
    public ShipmentResponse createShipment(CreateShipmentRequest request) {
        if (repository.existsByTrackingNumber(request.trackingNumber())) {
            throw new DuplicateTrackingNumberException(request.trackingNumber());
        }

        var shipment = new Shipment(
            request.trackingNumber(),
            request.origin(),
            request.destination()
        );
        var saved = repository.save(shipment);

        // Publish domain event — in prod this goes to Kafka
        eventPublisher.publish(new WarehouseEvent.ShipmentCreated(
            saved.getTrackingNumber(),
            saved.getOrigin(),
            saved.getDestination(),
            Instant.now()
        ));

        log.info("Created shipment: {}", saved.getTrackingNumber());
        return toResponse(saved);
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    public ShipmentResponse getByTrackingNumber(String trackingNumber) {
        return repository.findByTrackingNumber(trackingNumber)
            .map(this::toResponse)
            .orElseThrow(() -> new ShipmentNotFoundException(trackingNumber));
    }

    public ShipmentResponse getById(Long id) {
        return repository.findById(id)
            .map(this::toResponse)
            .orElseThrow(() -> new ShipmentNotFoundException(id));
    }

    public List<ShipmentSummary> getAllActive() {
        return repository.findActiveShipments()
            .stream()
            .map(this::toSummary)
            .toList();  // Java 16+ Stream.toList() — unmodifiable
    }

    public List<ShipmentSummary> getByStatus(ShipmentStatus status) {
        return repository.findByStatus(status)
            .stream()
            .map(this::toSummary)
            .toList();
    }

    // ── Update ───────────────────────────────────────────────────────────────

    @Transactional
    public ShipmentResponse updateStatus(String trackingNumber, UpdateStatusRequest request) {
        var shipment = repository.findByTrackingNumber(trackingNumber)
            .orElseThrow(() -> new ShipmentNotFoundException(trackingNumber));

        var previousStatus = shipment.getStatus();
        shipment.transitionTo(request.status());  // domain logic validates transition
        var saved = repository.save(shipment);

        // Publish status change event
        var event = buildStatusEvent(saved, previousStatus, request.status());
        eventPublisher.publish(event);

        log.info("Shipment {} transitioned: {} → {}", trackingNumber, previousStatus, request.status());
        return toResponse(saved);
    }

    @Transactional
    public ShipmentResponse cancelShipment(String trackingNumber, String reason) {
        var shipment = repository.findByTrackingNumber(trackingNumber)
            .orElseThrow(() -> new ShipmentNotFoundException(trackingNumber));

        shipment.transitionTo(ShipmentStatus.CANCELLED);
        var saved = repository.save(shipment);

        eventPublisher.publish(new WarehouseEvent.ShipmentCancelled(
            saved.getTrackingNumber(),
            reason,
            Instant.now()
        ));

        log.info("Cancelled shipment: {} — reason: {}", trackingNumber, reason);
        return toResponse(saved);
    }

    // ── Mapping ──────────────────────────────────────────────────────────────

    private ShipmentResponse toResponse(Shipment s) {
        return new ShipmentResponse(
            s.getId(),
            s.getTrackingNumber(),
            s.getOrigin(),
            s.getDestination(),
            s.getStatus(),
            s.getStatus().displayLabel(),   // Java 17 switch expression in enum
            s.getCreatedAt(),
            s.getUpdatedAt()
        );
    }

    private ShipmentSummary toSummary(Shipment s) {
        return new ShipmentSummary(
            s.getId(),
            s.getTrackingNumber(),
            s.getStatus(),
            s.getStatus().displayLabel()
        );
    }

    /**
     * Java 17 instanceof pattern matching — eliminates cast boilerplate.
     * Builds the correct event subtype based on the new status.
     */
    private WarehouseEvent buildStatusEvent(Shipment shipment,
                                            ShipmentStatus prev,
                                            ShipmentStatus next) {
        return new WarehouseEvent.ShipmentStatusChanged(
            shipment.getTrackingNumber(),
            prev,
            next,
            Instant.now()
        );
    }
}
