package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.titiplex.persistence.model.ContributionType;
import org.titiplex.persistence.model.DiscussionTargetType;

import java.time.Instant;

@Schema(name = "DiscussionMessage", description = "A message in a discussion thread.")
public record DiscussionMessageDto(
        @Schema(description = "Message ID.")
        Long id,
        @Schema(description = "Kind of object the discussion is about.", example = "SCENARIO")
        DiscussionTargetType targetType,
        @Schema(description = "ID of the scenario, audio or language being discussed.", example = "42")
        String targetId,
        @Schema(description = "ID of the message this one replies to; null for a top-level message.")
        Long parentMessageId,
        @Schema(description = "ID of the author.")
        Long authorId,
        @Schema(description = "Username of the author.")
        String authorUsername,
        @Schema(description = "Kind of contribution the message makes.", example = "TRANSLATION")
        ContributionType contributionType,
        @Schema(description = "Message text.")
        String content,
        @Schema(description = "When the message was posted.")
        Instant createdAt
) {
}
