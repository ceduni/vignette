package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.titiplex.persistence.model.AccreditationPermissionType;
import org.titiplex.persistence.model.AccreditationScopeType;

import java.time.Instant;

@Schema(name = "CommunityAccreditation", description = "A community permission granted to a user.")
public record CommunityAccreditationDto(
        @Schema(description = "Accreditation ID.")
        Long id,
        @Schema(description = "ID of the user holding the permission.")
        Long userId,
        @Schema(description = "Username of the user holding the permission.")
        String username,
        @Schema(description = "Granted permission.", example = "SCENARIO_EDIT")
        AccreditationPermissionType permissionType,
        @Schema(description = "Scope the permission applies to.", example = "SCENARIO")
        AccreditationScopeType scopeType,
        @Schema(description = "ID of the scenario, language or family the scope points to; null for GLOBAL.", example = "42")
        String targetId,
        @Schema(description = "ID of the admin who granted the permission.")
        Long grantedByUserId,
        @Schema(description = "When the permission was granted.")
        Instant grantedAt,
        @Schema(description = "Optional note left by the admin.")
        String note
) {
}
