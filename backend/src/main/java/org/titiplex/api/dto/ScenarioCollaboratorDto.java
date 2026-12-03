package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "ScenarioCollaborator", description = "A user invited to collaborate on a scenario.")
public record ScenarioCollaboratorDto(
        @Schema(description = "Collaboration ID.")
        Long id,
        @Schema(description = "ID of the scenario.")
        Long scenarioId,
        @Schema(description = "Title of the scenario.")
        String scenarioTitle,
        @Schema(description = "ID of the collaborator.")
        Long userId,
        @Schema(description = "Username of the collaborator.")
        String username,
        @Schema(description = "Display name of the collaborator.")
        String displayName,
        @Schema(description = "Role on the scenario: OWNER, EDITOR or VIEWER.", example = "EDITOR")
        String role,
        @Schema(description = "Invitation status: PENDING, ACCEPTED, DECLINED or EXPIRED.", example = "ACCEPTED")
        String status,
        @Schema(description = "Username of the user who sent the invitation.")
        String invitedByUsername,
        @Schema(description = "When the invitation was sent.")
        Instant invitedAt,
        @Schema(description = "When the invitation was accepted or declined; null while pending.")
        Instant respondedAt,
        @Schema(description = "When a pending invitation expires (7 days after it was sent).")
        Instant expiresAt
) {
}
