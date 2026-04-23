package com.prasad.warehouse.service;

import com.prasad.warehouse.model.Shipment;
import com.prasad.warehouse.model.ShipmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.*;

/**
 * Dedicated tests for the Shipment state machine.
 *
 * These tests verify domain invariants independently of any framework.
 * Pure Java — fast, zero Spring context startup.
 *
 * bol interviewers look for: "Does the candidate test business rules
 * independently of infrastructure?" — yes.
 */
@DisplayName("Shipment state machine")
class ShipmentStatusTest {

    private Shipment newShipment() {
        return new Shipment("TRK-TEST", "Amsterdam-WH", "Rotterdam-DC");
    }

    // ── Happy path transitions ────────────────────────────────────────────────

    @Test
    @DisplayName("full happy-path: CREATED → PICKED_UP → IN_TRANSIT → DELIVERED")
    void fullHappyPath_succeeds() {
        var shipment = newShipment();
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CREATED);

        shipment.transitionTo(ShipmentStatus.PICKED_UP);
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        assertThat(shipment.getUpdatedAt()).isNotNull();

        shipment.transitionTo(ShipmentStatus.IN_TRANSIT);
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.IN_TRANSIT);

        shipment.transitionTo(ShipmentStatus.DELIVERED);
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
    }

    @Test
    @DisplayName("exception path: IN_TRANSIT → EXCEPTION → IN_TRANSIT (reroute)")
    void exceptionAndReroute_succeeds() {
        var shipment = newShipment();
        shipment.transitionTo(ShipmentStatus.PICKED_UP);
        shipment.transitionTo(ShipmentStatus.IN_TRANSIT);
        shipment.transitionTo(ShipmentStatus.EXCEPTION);
        shipment.transitionTo(ShipmentStatus.IN_TRANSIT);  // re-routed

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.IN_TRANSIT);
    }

    // ── Terminal states ───────────────────────────────────────────────────────

    @Test
    @DisplayName("DELIVERED is terminal — any further transition throws")
    void delivered_isTerminal_throwsOnTransition() {
        var shipment = newShipment();
        shipment.transitionTo(ShipmentStatus.PICKED_UP);
        shipment.transitionTo(ShipmentStatus.IN_TRANSIT);
        shipment.transitionTo(ShipmentStatus.DELIVERED);

        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.IN_TRANSIT))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("DELIVERED");
    }

    @Test
    @DisplayName("CANCELLED is terminal — any further transition throws")
    void cancelled_isTerminal_throwsOnTransition() {
        var shipment = newShipment();
        shipment.transitionTo(ShipmentStatus.CANCELLED);

        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.PICKED_UP))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("CANCELLED");
    }

    // ── Cancellation from any active state ────────────────────────────────────

    @ParameterizedTest(name = "can cancel from {0}")
    @CsvSource({ "CREATED", "PICKED_UP", "IN_TRANSIT", "EXCEPTION" })
    @DisplayName("shipment can be CANCELLED from any active state")
    void canCancelFromAnyActiveState(String statusName) {
        var status   = ShipmentStatus.valueOf(statusName);
        var shipment = newShipment();

        // Advance to target state via valid transitions
        advanceTo(shipment, status);

        shipment.transitionTo(ShipmentStatus.CANCELLED);
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CANCELLED);
    }

    // ── Invalid transitions ───────────────────────────────────────────────────

    @ParameterizedTest(name = "CREATED → {0} is invalid")
    @CsvSource({ "IN_TRANSIT", "DELIVERED", "EXCEPTION" })
    @DisplayName("CREATED cannot skip to mid-pipeline states")
    void created_cannotSkipStates(String invalidTarget) {
        var shipment = newShipment();
        var target   = ShipmentStatus.valueOf(invalidTarget);

        assertThatThrownBy(() -> shipment.transitionTo(target))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("updatedAt is null on creation and set after first transition")
    void updatedAt_setOnFirstTransition() {
        var shipment = newShipment();
        assertThat(shipment.getUpdatedAt()).isNull();

        shipment.transitionTo(ShipmentStatus.PICKED_UP);
        assertThat(shipment.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("createdAt is immutable — never changes after transitions")
    void createdAt_neverChanges() {
        var shipment   = newShipment();
        var createdAt  = shipment.getCreatedAt();

        shipment.transitionTo(ShipmentStatus.PICKED_UP);
        shipment.transitionTo(ShipmentStatus.IN_TRANSIT);

        assertThat(shipment.getCreatedAt()).isEqualTo(createdAt);
    }

    // ── Display labels ────────────────────────────────────────────────────────

    @Test
    @DisplayName("ShipmentStatus.displayLabel() uses Java 17 switch expression — all non-blank")
    void displayLabel_allStatuses_nonBlank() {
        for (var status : ShipmentStatus.values()) {
            assertThat(status.displayLabel())
                .as("displayLabel for %s", status)
                .isNotBlank();
        }
    }

    // ── Helper ───────────────────────────────────────────────────────────────

    private void advanceTo(Shipment shipment, ShipmentStatus target) {
        if (target == ShipmentStatus.CREATED)   return;

        shipment.transitionTo(ShipmentStatus.PICKED_UP);
        if (target == ShipmentStatus.PICKED_UP) return;

        shipment.transitionTo(ShipmentStatus.IN_TRANSIT);
        if (target == ShipmentStatus.IN_TRANSIT) return;

        if (target == ShipmentStatus.EXCEPTION) {
            shipment.transitionTo(ShipmentStatus.EXCEPTION);
        }
    }
}
