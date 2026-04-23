package com.prasad.warehouse.controller;

import com.prasad.warehouse.dto.ShipmentDtos.*;
import com.prasad.warehouse.model.ShipmentStatus;
import com.prasad.warehouse.service.ShipmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for shipment management.
 *
 * API design principles followed:
 *  - Proper HTTP verbs (POST create, GET read, PATCH partial update, DELETE cancel)
 *  - Resource-oriented URLs (/api/v1/shipments/{trackingNumber})
 *  - Validation at boundary (@Valid on request bodies)
 *  - ProblemDetail error responses (RFC 7807) via GlobalExceptionHandler
 *  - Thin controller — all logic delegated to ShipmentService
 */
@RestController
@RequestMapping("/api/v1/shipments")
public class ShipmentController {

    private final ShipmentService shipmentService;

    public ShipmentController(ShipmentService shipmentService) {
        this.shipmentService = shipmentService;
    }

    /**
     * POST /api/v1/shipments
     * Create a new shipment. Returns 201 Created with the created resource.
     */
    @PostMapping
    public ResponseEntity<ShipmentResponse> create(
            @Valid @RequestBody CreateShipmentRequest request) {
        var response = shipmentService.createShipment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /api/v1/shipments/{trackingNumber}
     * Fetch a shipment by tracking number.
     */
    @GetMapping("/{trackingNumber}")
    public ResponseEntity<ShipmentResponse> getByTrackingNumber(
            @PathVariable String trackingNumber) {
        return ResponseEntity.ok(shipmentService.getByTrackingNumber(trackingNumber));
    }

    /**
     * GET /api/v1/shipments/active
     * List all active (non-terminal) shipments.
     */
    @GetMapping("/active")
    public ResponseEntity<List<ShipmentSummary>> getActive() {
        return ResponseEntity.ok(shipmentService.getAllActive());
    }

    /**
     * GET /api/v1/shipments?status=IN_TRANSIT
     * Filter shipments by status.
     */
    @GetMapping
    public ResponseEntity<List<ShipmentSummary>> getByStatus(
            @RequestParam ShipmentStatus status) {
        return ResponseEntity.ok(shipmentService.getByStatus(status));
    }

    /**
     * PATCH /api/v1/shipments/{trackingNumber}/status
     * Transition shipment to a new status.
     * Uses PATCH (not PUT) because we're updating a single field.
     */
    @PatchMapping("/{trackingNumber}/status")
    public ResponseEntity<ShipmentResponse> updateStatus(
            @PathVariable String trackingNumber,
            @Valid @RequestBody UpdateStatusRequest request) {
        return ResponseEntity.ok(shipmentService.updateStatus(trackingNumber, request));
    }

    /**
     * DELETE /api/v1/shipments/{trackingNumber}?reason=...
     * Cancel a shipment. Soft-delete via status transition.
     */
    @DeleteMapping("/{trackingNumber}")
    public ResponseEntity<ShipmentResponse> cancel(
            @PathVariable String trackingNumber,
            @RequestParam(defaultValue = "Cancelled by user") String reason) {
        return ResponseEntity.ok(shipmentService.cancelShipment(trackingNumber, reason));
    }
}
