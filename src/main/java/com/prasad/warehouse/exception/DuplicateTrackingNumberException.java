package com.prasad.warehouse.exception;

/**
 * Thrown when a shipment with the same tracking number already exists.
 */
public class DuplicateTrackingNumberException extends RuntimeException {

    public DuplicateTrackingNumberException(String trackingNumber) {
        super("A shipment with tracking number '%s' already exists".formatted(trackingNumber));
    }
}
