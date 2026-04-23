package com.prasad.warehouse.model;

import java.util.Set;

/**
 * Shipment lifecycle states.
 *
 * Java 17 feature: used with pattern matching in switch expressions
 * elsewhere in the codebase to exhaustively handle all states at compile time.
 *
 * Valid transitions:
 *   CREATED → PICKED_UP → IN_TRANSIT → DELIVERED
 *                       ↘ EXCEPTION → IN_TRANSIT (re-routed)
 *   Any state → CANCELLED (if not yet DELIVERED)
 */
public enum ShipmentStatus {

    CREATED {
        @Override public Set<ShipmentStatus> allowedTransitions() {
            return Set.of(PICKED_UP, CANCELLED);
        }
    },
    PICKED_UP {
        @Override public Set<ShipmentStatus> allowedTransitions() {
            return Set.of(IN_TRANSIT, CANCELLED);
        }
    },
    IN_TRANSIT {
        @Override public Set<ShipmentStatus> allowedTransitions() {
            return Set.of(DELIVERED, EXCEPTION, CANCELLED);
        }
    },
    DELIVERED {
        @Override public Set<ShipmentStatus> allowedTransitions() {
            return Set.of();  // terminal state
        }
    },
    EXCEPTION {
        @Override public Set<ShipmentStatus> allowedTransitions() {
            return Set.of(IN_TRANSIT, CANCELLED);
        }
    },
    CANCELLED {
        @Override public Set<ShipmentStatus> allowedTransitions() {
            return Set.of();  // terminal state
        }
    };

    public abstract Set<ShipmentStatus> allowedTransitions();

    public boolean canTransitionTo(ShipmentStatus next) {
        return allowedTransitions().contains(next);
    }

    /**
     * Java 17 pattern matching in switch — exhaustive, compiler-enforced.
     * Returns a human-readable label for each status.
     */
    public String displayLabel() {
        return switch (this) {
            case CREATED    -> "Shipment Created";
            case PICKED_UP  -> "Picked Up";
            case IN_TRANSIT -> "In Transit";
            case DELIVERED  -> "Delivered";
            case EXCEPTION  -> "Exception — Intervention Required";
            case CANCELLED  -> "Cancelled";
        };
    }
}
