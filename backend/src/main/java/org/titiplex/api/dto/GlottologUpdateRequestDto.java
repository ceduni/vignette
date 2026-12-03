package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "GlottologUpdateRequest", description = "Manual Glottolog update request deposited by an admin and picked up by the Python worker.")
public record GlottologUpdateRequestDto(
        @Schema(description = "Request ID.")
        Long id,
        @Schema(description = "Username of the admin who asked for the update.")
        String requestedByUsername,
        @Schema(description = "When the update was requested.")
        Instant requestedAt,
        @Schema(description = "Status: PENDING, CLAIMED, RUNNING, SUCCEEDED, FAILED or CANCELLED.", example = "RUNNING")
        String status,
        @Schema(description = "When a worker took the request.")
        Instant claimedAt,
        @Schema(description = "ID of the worker that took the request.")
        String claimedBy,
        @Schema(description = "Last time the worker reported it was still alive.")
        Instant heartbeatAt,
        @Schema(description = "When the import started.")
        Instant startedAt,
        @Schema(description = "When the import finished.")
        Instant finishedAt,
        @Schema(description = "ID of the resulting update history entry.")
        Long historyId,
        @Schema(description = "Error message when the update failed.")
        String errorMessage
) {
}
