package com.prasad.warehouse.service;

import com.prasad.warehouse.dto.ShipmentDtos.*;
import com.prasad.warehouse.event.InMemoryEventPublisher;
import com.prasad.warehouse.event.WarehouseEvent;
import com.prasad.warehouse.exception.DuplicateTrackingNumberException;
import com.prasad.warehouse.exception.ShipmentNotFoundException;
import com.prasad.warehouse.model.Shipment;
import com.prasad.warehouse.model.ShipmentStatus;
import com.prasad.warehouse.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

/**
 * Unit tests for ShipmentService.
 *
 * Demonstrates:
 *  - Mockito BDD style (given/when/then)
 *  - @Nested test classes for clear organisation
 *  - @DisplayName for readable test names
 *  - AssertJ fluent assertions
 *  - Parameterised tests with @EnumSource
 *  - Testing event publishing side-effects
 *  - Testing exception paths
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ShipmentService")
class ShipmentServiceTest {

    @Mock
    private ShipmentRepository repository;

    // Use the real InMemoryEventPublisher so we can assert events
    private InMemoryEventPublisher eventPublisher;

    private ShipmentService service;

    @BeforeEach
    void setUp() {
        eventPublisher = new InMemoryEventPublisher();
        service = new ShipmentService(repository, eventPublisher);
    }

    // ── Helper ───────────────────────────────────────────────────────────────

    private Shipment makeShipment(String tracking) {
        return new Shipment(tracking, "Amsterdam-WH", "Rotterdam-DC");
    }

    // ── Create ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("createShipment()")
    class CreateShipment {

        @Test
        @DisplayName("creates shipment and publishes ShipmentCreated event")
        void createShipment_happyPath() {
            // given
            var request = new CreateShipmentRequest("TRK-001", "Amsterdam-WH", "Rotterdam-DC");
            var saved   = makeShipment("TRK-001");

            given(repository.existsByTrackingNumber("TRK-001")).willReturn(false);
            given(repository.save(any(Shipment.class))).willReturn(saved);

            // when
            var response = service.createShipment(request);

            // then — response is correct
            assertThat(response.trackingNumber()).isEqualTo("TRK-001");
            assertThat(response.status()).isEqualTo(ShipmentStatus.CREATED);
            assertThat(response.origin()).isEqualTo("Amsterdam-WH");

            // then — event was published
            var events = eventPublisher.getPublishedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(WarehouseEvent.ShipmentCreated.class);

            var createdEvent = (WarehouseEvent.ShipmentCreated) events.get(0);
            assertThat(createdEvent.trackingNumber()).isEqualTo("TRK-001");
            assertThat(createdEvent.origin()).isEqualTo("Amsterdam-WH");
        }

        @Test
        @DisplayName("throws DuplicateTrackingNumberException for duplicate tracking number")
        void createShipment_duplicateTracking_throwsException() {
            // given
            var request = new CreateShipmentRequest("TRK-DUP", "A", "B");
            given(repository.existsByTrackingNumber("TRK-DUP")).willReturn(true);

            // when / then
            assertThatThrownBy(() -> service.createShipment(request))
                .isInstanceOf(DuplicateTrackingNumberException.class)
                .hasMessageContaining("TRK-DUP");

            // No save, no event
            then(repository).should(never()).save(any());
            assertThat(eventPublisher.getPublishedEvents()).isEmpty();
        }
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getByTrackingNumber()")
    class GetByTrackingNumber {

        @Test
        @DisplayName("returns shipment when found")
        void getByTrackingNumber_found() {
            // given
            given(repository.findByTrackingNumber("TRK-001"))
                .willReturn(Optional.of(makeShipment("TRK-001")));

            // when
            var response = service.getByTrackingNumber("TRK-001");

            // then
            assertThat(response.trackingNumber()).isEqualTo("TRK-001");
            assertThat(response.statusLabel()).isNotBlank();
        }

        @Test
        @DisplayName("throws ShipmentNotFoundException when not found")
        void getByTrackingNumber_notFound_throws() {
            // given
            given(repository.findByTrackingNumber("MISSING"))
                .willReturn(Optional.empty());

            // when / then
            assertThatThrownBy(() -> service.getByTrackingNumber("MISSING"))
                .isInstanceOf(ShipmentNotFoundException.class)
                .hasMessageContaining("MISSING");
        }
    }

    // ── Status transitions ────────────────────────────────────────────────────

    @Nested
    @DisplayName("updateStatus()")
    class UpdateStatus {

        @Test
        @DisplayName("valid transition: CREATED → PICKED_UP publishes StatusChanged event")
        void updateStatus_validTransition() {
            // given
            var shipment = makeShipment("TRK-002");
            given(repository.findByTrackingNumber("TRK-002")).willReturn(Optional.of(shipment));
            given(repository.save(any())).willReturn(shipment);

            var request = new UpdateStatusRequest(ShipmentStatus.PICKED_UP);

            // when
            service.updateStatus("TRK-002", request);

            // then — event published
            var events = eventPublisher.getPublishedEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(WarehouseEvent.ShipmentStatusChanged.class);

            var statusEvent = (WarehouseEvent.ShipmentStatusChanged) events.get(0);
            assertThat(statusEvent.previousStatus()).isEqualTo(ShipmentStatus.CREATED);
            assertThat(statusEvent.newStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        }

        @Test
        @DisplayName("invalid transition: DELIVERED → IN_TRANSIT throws IllegalStateException")
        void updateStatus_invalidTransition_throws() {
            // given — ship is in terminal DELIVERED state
            var shipment = makeShipment("TRK-003");
            // Advance to DELIVERED via valid transitions
            shipment.transitionTo(ShipmentStatus.PICKED_UP);
            shipment.transitionTo(ShipmentStatus.IN_TRANSIT);
            shipment.transitionTo(ShipmentStatus.DELIVERED);

            given(repository.findByTrackingNumber("TRK-003")).willReturn(Optional.of(shipment));

            var request = new UpdateStatusRequest(ShipmentStatus.IN_TRANSIT);

            // when / then
            assertThatThrownBy(() -> service.updateStatus("TRK-003", request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DELIVERED")
                .hasMessageContaining("IN_TRANSIT");

            // No event on failed transition
            assertThat(eventPublisher.getPublishedEvents()).isEmpty();
        }
    }

    // ── Cancel ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("cancelShipment()")
    class CancelShipment {

        @Test
        @DisplayName("cancels shipment and publishes ShipmentCancelled event with reason")
        void cancelShipment_publishesCancelledEvent() {
            // given
            var shipment = makeShipment("TRK-004");
            given(repository.findByTrackingNumber("TRK-004")).willReturn(Optional.of(shipment));
            given(repository.save(any())).willReturn(shipment);

            // when
            service.cancelShipment("TRK-004", "Damaged in transit");

            // then
            var events = eventPublisher.getPublishedEvents();
            assertThat(events).hasSize(1);

            var cancelled = (WarehouseEvent.ShipmentCancelled) events.get(0);
            assertThat(cancelled.reason()).isEqualTo("Damaged in transit");
            assertThat(cancelled.trackingNumber()).isEqualTo("TRK-004");
        }
    }

    // ── ShipmentStatus state machine ──────────────────────────────────────────

    @Nested
    @DisplayName("ShipmentStatus state machine")
    class ShipmentStatusMachine {

        @Test
        @DisplayName("DELIVERED is a terminal state — no outgoing transitions")
        void delivered_isTerminal() {
            assertThat(ShipmentStatus.DELIVERED.allowedTransitions()).isEmpty();
        }

        @Test
        @DisplayName("CANCELLED is a terminal state — no outgoing transitions")
        void cancelled_isTerminal() {
            assertThat(ShipmentStatus.CANCELLED.allowedTransitions()).isEmpty();
        }

        @Test
        @DisplayName("CREATED can transition to PICKED_UP or CANCELLED")
        void created_allowedTransitions() {
            assertThat(ShipmentStatus.CREATED.allowedTransitions())
                .containsExactlyInAnyOrder(ShipmentStatus.PICKED_UP, ShipmentStatus.CANCELLED);
        }

        @ParameterizedTest(name = "displayLabel() is non-blank for {0}")
        @EnumSource(ShipmentStatus.class)
        @DisplayName("every status has a non-blank display label")
        void allStatuses_haveDisplayLabel(ShipmentStatus status) {
            assertThat(status.displayLabel()).isNotBlank();
        }
    }

    // ── Java 17 sealed event hierarchy ────────────────────────────────────────

    @Nested
    @DisplayName("WarehouseEvent sealed type")
    class WarehouseEventTests {

        @Test
        @DisplayName("WarehouseEvent.describe() works for all subtypes via pattern matching")
        void describe_handlesAllSubtypes() {
            // ShipmentCreated
            var created = new WarehouseEvent.ShipmentCreated(
                "TRK-X", "Src", "Dst", java.time.Instant.now());
            assertThat(WarehouseEvent.describe(created))
                .contains("TRK-X").contains("Src").contains("Dst");

            // ShipmentStatusChanged
            var changed = new WarehouseEvent.ShipmentStatusChanged(
                "TRK-X", ShipmentStatus.CREATED, ShipmentStatus.PICKED_UP, java.time.Instant.now());
            assertThat(WarehouseEvent.describe(changed))
                .contains("TRK-X").contains("CREATED").contains("PICKED_UP");

            // ShipmentCancelled
            var cancelled = new WarehouseEvent.ShipmentCancelled(
                "TRK-X", "Weather delay", java.time.Instant.now());
            assertThat(WarehouseEvent.describe(cancelled))
                .contains("TRK-X").contains("Weather delay");
        }
    }
}
