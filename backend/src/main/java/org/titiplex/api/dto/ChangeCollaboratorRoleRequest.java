package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ChangeCollaboratorRoleRequest", description = "Request body for changing a collaborator's role.")
public record ChangeCollaboratorRoleRequest(
        @Schema(description = "New role: OWNER, EDITOR or VIEWER.", example = "EDITOR")
        String role
) {
}
