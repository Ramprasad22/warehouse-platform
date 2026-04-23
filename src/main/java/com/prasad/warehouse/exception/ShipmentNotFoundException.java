package com.prasad.warehouse.exception;

/**
 * Thrown when a requested shipment does not exist.
 */
public class ShipmentNotFoundException extends RuntimeException {

    public ShipmentNotFoundException(String trackingNumber) {
        super("Shipment not found with tracking number: " + trackingNumber);
    }

    public ShipmentNotFoundException(Long id) {
        super("Shipment not found with id: " + id);
    }
}
