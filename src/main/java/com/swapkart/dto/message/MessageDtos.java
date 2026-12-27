package com.swapkart.dto.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

public class MessageDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MessageDto {
        private Long id;
        private String conversationKey;
        private Long exchangeId;
        private String exchangeReferenceCode;
        private Long senderId;
        private String senderName;
        private String senderImageUrl;
        private Long recipientId;
        private String recipientName;
        private String content;
        private boolean read;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConversationSummaryDto {
        private String conversationKey;
        private Long otherUserId;
        private String otherUserName;
        private String otherUserImageUrl;
        private Long exchangeId;
        private String exchangeReferenceCode;
        private String exchangeStatus;
        private String lastMessage;
        private Instant lastMessageAt;
        private long unreadCount;
    }

    @Data
    public static class SendMessageRequest {
        @NotNull(message = "Recipient is required")
        private Long recipientId;

        private Long exchangeId;

        @NotBlank(message = "Message content cannot be empty")
        @Size(max = 3000, message = "Message is too long")
        private String content;
    }
}
