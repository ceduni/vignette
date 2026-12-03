package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ReviewAccreditationRequestBody", description = "Request body for approving or rejecting an accreditation request.")
public record ReviewAccreditationRequestBody(
        @Schema(description = "True to approve the request, false to reject it.")
        boolean approved,
        @Schema(description = "Optional note shown to the requester.", example = "Approved by admin.")
        String reviewNote
) {
}
