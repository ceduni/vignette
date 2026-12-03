package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.titiplex.persistence.model.AccreditationPermissionType;
import org.titiplex.persistence.model.AccreditationScopeType;

@Schema(name = "CreateAccreditationRequestBody", description = "Request body for asking for a community permission.")
public record CreateAccreditationRequestBody(
        @Schema(description = "Permission being requested.", example = "SCENARIO_EDIT")
        AccreditationPermissionType permissionType,
        @Schema(description = "Scope the permission applies to.", example = "SCENARIO")
        AccreditationScopeType scopeType,
        @Schema(description = "ID of the scenario, language or family the scope points to; null for GLOBAL.", example = "42")
        String targetId,
        @Schema(description = "Why the user is asking for this permission.", example = "I am a native speaker and want to help with transcriptions.")
        String motivation
) {
}
