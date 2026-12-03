package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ScenarioInteractionStatus", description = "Like and bookmark state of a scenario for the current user, returned by every like/bookmark endpoint.")
public record ScenarioInteractionStatusDto(
        @Schema(description = "Whether the current user has liked the scenario.")
        boolean liked,
        @Schema(description = "Whether the current user has bookmarked the scenario.")
        boolean bookmarked,
        @Schema(description = "Total number of likes on the scenario.", example = "12")
        long likeCount
) {
}
