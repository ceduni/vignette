package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UpdateLanguageRequest", description = "Request body for editing a language. Null fields are left unchanged; blank text fields are cleared.")
public record UpdateLanguageRequest(
        @Schema(description = "Language name.", example = "Tachelhit")
        String name,
        @Schema(description = "Classification level: language, dialect or family.", example = "language")
        String level,
        @Schema(description = "Whether the entry is book-kept (its classification is no longer accepted).")
        Boolean bookkeeping,
        @Schema(description = "ISO 639-3 code.", example = "shi")
        String iso639P3code,
        @Schema(description = "Latitude in decimal degrees.", example = "30.0")
        Float latitude,
        @Schema(description = "Longitude in decimal degrees.", example = "-8.5")
        Float longitude,
        @Schema(description = "Space-separated ISO country codes where the language is spoken.", example = "MA DZ")
        String countryIds,
        @Schema(description = "Glottolog ID of the top-level family.", example = "afro1255")
        String familyId,
        @Schema(description = "Glottolog ID of the parent language, group or family.", example = "berb1260")
        String parentId,
        @Schema(description = "Plain-text description.")
        String description,
        @Schema(description = "Description with markup.")
        String markupDescription
) {
}
