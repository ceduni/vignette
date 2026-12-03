package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "VignetteScene", description = "A drawing saved in the user's Vignette Maker library (not attached to a scenario).")
public record VignetteSceneDto(
        @Schema(description = "Saved scene ID.")
        Long id,
        @Schema(description = "Name given to the saved scene.", example = "Market square")
        String name,
        @Schema(description = "Vignette Maker drawing, as a JSON string.", example = "{\"people\":[],\"nextId\":1}")
        String sceneJson,
        @Schema(description = "When the scene was first saved.")
        Instant createdAt,
        @Schema(description = "When the scene was last saved.")
        Instant updatedAt
) {
}
