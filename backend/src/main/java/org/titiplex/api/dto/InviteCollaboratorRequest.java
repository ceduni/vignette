package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "InviteCollaboratorRequest", description = "Request body for inviting a user to collaborate on a scenario.")
public record InviteCollaboratorRequest(
        @Schema(description = "Username of the user to invite.", example = "alice")
        String username,
        @Schema(description = "Role given once the invitation is accepted: EDITOR or VIEWER.", example = "EDITOR")
        String role
) {
}
