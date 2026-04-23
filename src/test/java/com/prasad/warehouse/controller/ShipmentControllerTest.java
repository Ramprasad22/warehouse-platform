package com.prasad.warehouse.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prasad.warehouse.dto.ShipmentDtos.*;
import com.prasad.warehouse.exception.DuplicateTrackingNumberException;
import com.prasad.warehouse.exception.ShipmentNotFoundException;
import com.prasad.warehouse.model.ShipmentStatus;
import com.prasad.warehouse.service.ShipmentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller-layer tests using MockMvc — no running server needed.
 *
 * Tests the HTTP contract:
 *  - Correct HTTP status codes per scenario
 *  - Request body validation (400 on invalid input)
 *  - Response body shape
 *  - Error responses (RFC 7807 ProblemDetail)
 *  - URL routing
 */
@WebMvcTest(ShipmentController.class)
@DisplayName("ShipmentController")
class ShipmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ShipmentService shipmentService;

    // ── Helper ───────────────────────────────────────────────────────────────

    private ShipmentResponse sampleResponse(String tracking, ShipmentStatus status) {
        return new ShipmentResponse(
            1L, tracking, "Amsterdam-WH", "Rotterdam-DC",
            status, status.displayLabel(), Instant.now(), null
        );
    }

    private String json(Object obj) throws Exception {
        return objectMapper.writeValueAsString(obj);
    }

    // ── POST /api/v1/shipments ────────────────────────────────────────────────

    @Nested
    @DisplayName("POST /api/v1/shipments")
    class CreateShipment {

        @Test
        @DisplayName("returns 201 Created with response body on success")
        void create_success_returns201() throws Exception {
            var request  = new CreateShipmentRequest("TRK-001", "Amsterdam-WH", "Rotterdam-DC");
            var response = sampleResponse("TRK-001", ShipmentStatus.CREATED);

            given(shipmentService.createShipment(any())).willReturn(response);

            mockMvc.perform(post("/api/v1/shipments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trackingNumber").value("TRK-001"))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.statusLabel").value("Shipment Created"))
                .andExpect(jsonPath("$.origin").value("Amsterdam-WH"));
        }

        @Test
        @DisplayName("returns 409 Conflict when tracking number already exists")
        void create_duplicateTracking_returns409() throws Exception {
            var request = new CreateShipmentRequest("TRK-DUP", "A", "B");

            given(shipmentService.createShipment(any()))
                .willThrow(new DuplicateTrackingNumberException("TRK-DUP"));

            mockMvc.perform(post("/api/v1/shipments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Duplicate Tracking Number"))
                .andExpect(jsonPath("$.detail").exists());
        }

        @Test
        @DisplayName("returns 400 Bad Request when trackingNumber is blank")
        void create_blankTrackingNumber_returns400() throws Exception {
            var request = new CreateShipmentRequest("", "Amsterdam-WH", "Rotterdam-DC");

            mockMvc.perform(post("/api/v1/shipments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.detail").exists());
        }

        @Test
        @DisplayName("returns 400 Bad Request when origin is missing")
        void create_missingOrigin_returns400() throws Exception {
            // Send raw JSON with missing field
            String badJson = """
                {
                  "trackingNumber": "TRK-001",
                  "destination": "Rotterdam-DC"
                }
                """;

            mockMvc.perform(post("/api/v1/shipments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(badJson))
                .andExpect(status().isBadRequest());
        }
    }

    // ── GET /api/v1/shipments/{trackingNumber} ────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/shipments/{trackingNumber}")
    class GetShipment {

        @Test
        @DisplayName("returns 200 OK with shipment when found")
        void get_found_returns200() throws Exception {
            var response = sampleResponse("TRK-001", ShipmentStatus.IN_TRANSIT);
            given(shipmentService.getByTrackingNumber("TRK-001")).willReturn(response);

            mockMvc.perform(get("/api/v1/shipments/TRK-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingNumber").value("TRK-001"))
                .andExpect(jsonPath("$.status").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.statusLabel").value("In Transit"));
        }

        @Test
        @DisplayName("returns 404 Not Found when shipment does not exist")
        void get_notFound_returns404() throws Exception {
            given(shipmentService.getByTrackingNumber("MISSING"))
                .willThrow(new ShipmentNotFoundException("MISSING"));

            mockMvc.perform(get("/api/v1/shipments/MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Shipment Not Found"))
                .andExpect(jsonPath("$.detail").value(
                    "Shipment not found with tracking number: MISSING"));
        }
    }

    // ── GET /api/v1/shipments/active ──────────────────────────────────────────

    @Nested
    @DisplayName("GET /api/v1/shipments/active")
    class GetActiveShipments {

        @Test
        @DisplayName("returns 200 OK with list of active shipments")
        void getActive_returnsList() throws Exception {
            var summaries = List.of(
                new ShipmentSummary(1L, "TRK-001", ShipmentStatus.IN_TRANSIT, "In Transit"),
                new ShipmentSummary(2L, "TRK-002", ShipmentStatus.PICKED_UP,  "Picked Up")
            );
            given(shipmentService.getAllActive()).willReturn(summaries);

            mockMvc.perform(get("/api/v1/shipments/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].trackingNumber").value("TRK-001"))
                .andExpect(jsonPath("$[1].trackingNumber").value("TRK-002"));
        }

        @Test
        @DisplayName("returns 200 OK with empty list when no active shipments")
        void getActive_empty_returnsEmptyList() throws Exception {
            given(shipmentService.getAllActive()).willReturn(List.of());

            mockMvc.perform(get("/api/v1/shipments/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        }
    }

    // ── PATCH /api/v1/shipments/{trackingNumber}/status ───────────────────────

    @Nested
    @DisplayName("PATCH /api/v1/shipments/{trackingNumber}/status")
    class UpdateStatus {

        @Test
        @DisplayName("returns 200 OK after valid status transition")
        void updateStatus_valid_returns200() throws Exception {
            var request  = new UpdateStatusRequest(ShipmentStatus.PICKED_UP);
            var response = sampleResponse("TRK-001", ShipmentStatus.PICKED_UP);

            given(shipmentService.updateStatus(eq("TRK-001"), any())).willReturn(response);

            mockMvc.perform(patch("/api/v1/shipments/TRK-001/status")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PICKED_UP"));
        }

        @Test
        @DisplayName("returns 422 Unprocessable Entity on invalid state transition")
        void updateStatus_invalidTransition_returns422() throws Exception {
            var request = new UpdateStatusRequest(ShipmentStatus.IN_TRANSIT);

            given(shipmentService.updateStatus(eq("TRK-001"), any()))
                .willThrow(new IllegalStateException(
                    "Cannot transition shipment from DELIVERED to IN_TRANSIT"));

            mockMvc.perform(patch("/api/v1/shipments/TRK-001/status")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Invalid State Transition"));
        }

        @Test
        @DisplayName("returns 400 Bad Request when status is null")
        void updateStatus_nullStatus_returns400() throws Exception {
            String badJson = """
                { "status": null }
                """;

            mockMvc.perform(patch("/api/v1/shipments/TRK-001/status")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(badJson))
                .andExpect(status().isBadRequest());
        }
    }

    // ── DELETE /api/v1/shipments/{trackingNumber} ─────────────────────────────

    @Nested
    @DisplayName("DELETE /api/v1/shipments/{trackingNumber}")
    class CancelShipment {

        @Test
        @DisplayName("returns 200 OK with cancelled shipment")
        void cancel_success_returns200() throws Exception {
            var response = sampleResponse("TRK-001", ShipmentStatus.CANCELLED);
            given(shipmentService.cancelShipment(eq("TRK-001"), anyString()))
                .willReturn(response);

            mockMvc.perform(delete("/api/v1/shipments/TRK-001")
                    .param("reason", "Customer request"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        }

        @Test
        @DisplayName("uses default reason when reason param is omitted")
        void cancel_defaultReason_returns200() throws Exception {
            var response = sampleResponse("TRK-001", ShipmentStatus.CANCELLED);
            given(shipmentService.cancelShipment(eq("TRK-001"), eq("Cancelled by user")))
                .willReturn(response);

            mockMvc.perform(delete("/api/v1/shipments/TRK-001"))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("returns 404 when cancelling non-existent shipment")
        void cancel_notFound_returns404() throws Exception {
            given(shipmentService.cancelShipment(eq("GHOST"), anyString()))
                .willThrow(new ShipmentNotFoundException("GHOST"));

            mockMvc.perform(delete("/api/v1/shipments/GHOST"))
                .andExpect(status().isNotFound());
        }
    }
}
