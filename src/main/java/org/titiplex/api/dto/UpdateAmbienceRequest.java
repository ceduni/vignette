package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UpdateAmbienceRequest", description = "Request body for changing how a scenario's ambience is played.")
public record UpdateAmbienceRequest(
        @Schema(description = "Playback volume, from 0 to 100.", example = "60", minimum = "0", maximum = "100")
        Integer volume,
        @Schema(description = "Whether the ambience loops.")
        Boolean loop
) {
}
