package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UpdateAudioGlossRequest", description = "Request body for updating the linguistic annotation of an audio take.")
public record UpdateAudioGlossRequest(
        @Schema(description = "Transcription of what is said.", example = "Azul fellawen")
        String transcription,
        @Schema(description = "Word-by-word gloss.", example = "hello on.you.PL")
        String gloss,
        @Schema(description = "Free translation.", example = "Hello everyone")
        String freeTranslation
) {
}
