package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.titiplex.persistence.model.AccreditationPermissionType;
import org.titiplex.persistence.model.AccreditationRequestStatus;
import org.titiplex.persistence.model.AccreditationScopeType;

import java.time.Instant;

@Schema(name = "AccreditationRequest", description = "A user's request for a community permission, and its review outcome.")
public record AccreditationRequestDto(
        @Schema(description = "Request ID.")
        Long id,
        @Schema(description = "ID of the user who made the request.")
        Long requestedByUserId,
        @Schema(description = "Username of the user who made the request.")
        String requestedByUsername,
        @Schema(description = "Permission being requested or granted.", example = "SCENARIO_EDIT")
        AccreditationPermissionType permissionType,
        @Schema(description = "Scope the permission applies to.", example = "SCENARIO")
        AccreditationScopeType scopeType,
        @Schema(description = "ID of the scenario, language or family the scope points to; null for GLOBAL.", example = "42")
        String targetId,
        @Schema(description = "Why the user is asking for this permission.")
        String motivation,
        @Schema(description = "Review status.", example = "PENDING")
        AccreditationRequestStatus status,
        @Schema(description = "ID of the admin who reviewed the request; null while pending.")
        Long reviewedByUserId,
        @Schema(description = "Note left by the reviewer.")
        String reviewNote,
        @Schema(description = "When the request was made.")
        Instant createdAt,
        @Schema(description = "When the request was reviewed; null while pending.")
        Instant reviewedAt
) {
}
