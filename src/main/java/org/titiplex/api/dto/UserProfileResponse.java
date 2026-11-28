package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;

@Schema(name = "UserProfileResponse", description = "Profile of the logged-in user, including private fields.")
public record UserProfileResponse(
        @Schema(description = "User ID.")
        Long id,
        @Schema(description = "Username.", example = "alice")
        String username,
        @Schema(description = "Email address (only returned to the user themselves).", example = "alice@example.org")
        String email,
        @Schema(description = "Name shown to other users.", example = "Alice Martin")
        String displayName,
        @Schema(description = "Short biography.")
        String bio,
        @Schema(description = "University or organisation.", example = "Université de Montréal")
        String institution,
        @Schema(description = "Research interests, free text.", example = "Berber languages, field recording")
        String researchInterests,
        @Schema(description = "Whether the profile is visible to other users.")
        boolean profilePublic,
        @Schema(description = "Granted roles.", example = "[\"ROLE_USER\"]")
        Set<String> roles,
        @Schema(description = "Academic affiliations, one per entry.")
        Set<String> academyAffiliations
) {
}
