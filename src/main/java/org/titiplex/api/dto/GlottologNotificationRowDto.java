package org.titiplex.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "GlottologNotificationRow", description = "One Glottolog admin email notification.")
public record GlottologNotificationRowDto(
        @Schema(description = "Notification ID.")
        Long id,
        @Schema(description = "When the notification was created.")
        Instant createdAt,
        @Schema(description = "Recipient email address.", example = "admin@example.org")
        String toEmail,
        @Schema(description = "Email subject.")
        String subject,
        @Schema(description = "Email body (plain text).")
        String body,
        @Schema(description = "Delivery status: OUTBOX, SENT or FAILED.", example = "SENT")
        String deliveryStatus,
        @Schema(description = "Error or SMTP detail about the delivery, if any.")
        String deliveryDetail,
        @Schema(description = "ID of the Glottolog update run the email reports on.")
        Long historyId,
        @Schema(description = "How the run was triggered.", example = "AUTO")
        String triggerType,
        @Schema(description = "Pipeline status reported by the email.", example = "NO_CHANGE")
        String pipelineStatus
) {
}
