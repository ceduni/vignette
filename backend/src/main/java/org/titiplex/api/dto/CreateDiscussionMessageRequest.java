package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.titiplex.persistence.model.ContributionType;
import org.titiplex.persistence.model.DiscussionTargetType;

@Schema(name = "CreateDiscussionMessageRequest", description = "Request body for posting a message in a discussion thread.")
public record CreateDiscussionMessageRequest(
        @Schema(description = "Kind of object the discussion is about.", example = "SCENARIO")
        DiscussionTargetType targetType,
        @Schema(description = "ID of the scenario, audio or language being discussed.", example = "42")
        String targetId,
        @Schema(description = "ID of the message being replied to; null for a top-level message.")
        Long parentMessageId,
        @Schema(description = "Kind of contribution the message makes.", example = "TRANSLATION")
        ContributionType contributionType,
        @Schema(description = "Message text.", example = "I think this word means \"market\".")
        String content
) {
}
