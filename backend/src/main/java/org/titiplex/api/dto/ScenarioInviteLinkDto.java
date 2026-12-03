package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "ScenarioInviteLink", description = "Shareable link that lets users join a scenario as collaborators.")
public record ScenarioInviteLinkDto(
        @Schema(description = "Invite link ID.")
        Long id,
        @Schema(description = "ID of the scenario.")
        Long scenarioId,
        @Schema(description = "Secret token used in the join URL.")
        String token,
        @Schema(description = "Role given to users joining through the link: EDITOR or VIEWER.", example = "EDITOR")
        String role,
        @Schema(description = "Username of the owner who created the link.")
        String createdByUsername,
        @Schema(description = "When the link was created.")
        Instant createdAt,
        @Schema(description = "When the link stops working (7 days after creation).")
        Instant expiresAt,
        @Schema(description = "False once the link has been revoked.")
        boolean active,
        @Schema(description = "Maximum number of users who can join; null for unlimited.", example = "5")
        Integer maxUses,
        @Schema(description = "Number of users who have joined through the link.", example = "2")
        int useCount
) {
}
