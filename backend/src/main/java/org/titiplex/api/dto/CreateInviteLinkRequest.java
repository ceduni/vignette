package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "CreateInviteLinkRequest", description = "Request body for creating a shareable invite link.")
public record CreateInviteLinkRequest(
        @Schema(description = "Role given to users joining through the link: EDITOR or VIEWER.", example = "VIEWER")
        String role,
        @Schema(description = "Maximum number of users who can join with the link; null for unlimited.", example = "5")
        Integer maxUses
) {
}
