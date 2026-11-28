package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.titiplex.persistence.model.AccreditationPermissionType;
import org.titiplex.persistence.model.AccreditationScopeType;

@Schema(name = "GrantAccreditationBody", description = "Request body for an admin granting a community permission directly.")
public record GrantAccreditationBody(
        @Schema(description = "ID of the user receiving the permission.", example = "12")
        Long userId,
        @Schema(description = "Permission to grant.", example = "COMMUNITY_REVIEW")
        AccreditationPermissionType permissionType,
        @Schema(description = "Scope the permission applies to.", example = "GLOBAL")
        AccreditationScopeType scopeType,
        @Schema(description = "ID of the scenario, language or family the scope points to; null for GLOBAL.", example = "42")
        String targetId,
        @Schema(description = "Optional note explaining the grant.")
        String note
) {
}
