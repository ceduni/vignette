package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "LanguagePermissions", description = "What the current user is allowed to do on a language.")
public record LanguagePermissionsDto(
        @Schema(description = "Whether the current user can edit the language.")
        boolean canEdit
) {
}
