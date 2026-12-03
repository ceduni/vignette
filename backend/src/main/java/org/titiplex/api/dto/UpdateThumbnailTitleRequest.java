package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UpdateThumbnailTitleRequest", description = "Request body for renaming a scene.")
public record UpdateThumbnailTitleRequest(
        @Schema(description = "New scene title.", example = "At the market")
        String title
) {
}
