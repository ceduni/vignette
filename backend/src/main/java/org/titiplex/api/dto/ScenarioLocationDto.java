package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ScenarioLocation", description = "The setting of a story, independent of the language's geographic reference point.")
public record ScenarioLocationDto(
        @Schema(description = "Name of the place.", example = "Marrakesh")
        String name,
        @Schema(description = "Latitude in decimal degrees.", example = "31.63")
        Double latitude,
        @Schema(description = "Longitude in decimal degrees.", example = "-8.01")
        Double longitude
) {
}
