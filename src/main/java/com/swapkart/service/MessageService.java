package com.swapkart.service;

import com.swapkart.dto.message.MessageDtos;
import com.swapkart.entity.ExchangeRequest;
import com.swapkart.entity.Message;
import com.swapkart.entity.User;
import com.swapkart.enums.NotificationType;
import com.swapkart.exception.BadRequestException;
import com.swapkart.exception.ForbiddenException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.ExchangeRequestRepository;
import com.swapkart.repository.MessageRepository;
import com.swapkart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ExchangeRequestRepository exchangeRepository;
    private final NotificationService notificationService;
    private final DtoMapper dtoMapper;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional
    public MessageDtos.MessageDto sendMessage(Long senderId, MessageDtos.SendMessageRequest req) {
        if (senderId.equals(req.getRecipientId())) {
            throw new BadRequestException("You cannot send a message to yourself.");
        }
        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new ResourceNotFoundException("Sender not found."));
        User recipient = userRepository.findById(req.getRecipientId())
                .orElseThrow(() -> new ResourceNotFoundException("Recipient not found."));

        ExchangeRequest exchange = null;
        if (req.getExchangeId() != null) {
            exchange = exchangeRepository.findById(req.getExchangeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Exchange not found."));
            if (!exchange.isParticipant(senderId) || !exchange.isParticipant(recipient.getId())) {
                throw new ForbiddenException("Only participants of this exchange can message inside it.");
            }
        }

        String conversationKey = Message.buildConversationKey(senderId, recipient.getId(),
                exchange != null ? exchange.getId() : null);

        Message message = Message.builder()
                .conversationKey(conversationKey)
                .exchangeRequest(exchange)
                .sender(sender)
                .recipient(recipient)
                .content(req.getContent().trim())
                .read(false)
                .build();
        message = messageRepository.save(message);
        MessageDtos.MessageDto dto = dtoMapper.toMessageDto(message);

        // Push real-time over STOMP WebSocket
        try {
            messagingTemplate.convertAndSend("/topic/chat/" + conversationKey, dto);
        } catch (Exception ex) {
            log.debug("WebSocket chat broadcast skipped: {}", ex.getMessage());
        }

        String preview = dto.getContent().length() > 80 ? dto.getContent().substring(0, 80) + "..." : dto.getContent();
        notificationService.create(
                recipient,
                NotificationType.NEW_MESSAGE,
                "New message from " + sender.getFullName(),
                preview,
                "/messages?conversation=" + conversationKey
        );

        return dto;
    }

    @Transactional(readOnly = true)
    public List<MessageDtos.ConversationSummaryDto> getConversations(Long userId) {
        List<Message> allMessages = messageRepository.findAllForUser(userId);
        Map<String, MessageDtos.ConversationSummaryDto> summaries = new LinkedHashMap<>();

        for (Message m : allMessages) {
            String key = m.getConversationKey();
            if (!summaries.containsKey(key)) {
                User other = m.getSender().getId().equals(userId) ? m.getRecipient() : m.getSender();
                long unread = messageRepository.countByConversationKeyAndRecipientIdAndReadFalse(key, userId);
                summaries.put(key, MessageDtos.ConversationSummaryDto.builder()
                        .conversationKey(key)
                        .otherUserId(other.getId())
                        .otherUserName(other.getFullName())
                        .otherUserImageUrl(other.getProfileImageUrl())
                        .exchangeId(m.getExchangeRequest() != null ? m.getExchangeRequest().getId() : null)
                        .exchangeReferenceCode(m.getExchangeRequest() != null ? m.getExchangeRequest().getReferenceCode() : null)
                        .exchangeStatus(m.getExchangeRequest() != null ? m.getExchangeRequest().getStatus().name() : null)
                        .lastMessage(m.getContent())
                        .lastMessageAt(m.getCreatedAt())
                        .unreadCount(unread)
                        .build());
            }
        }
        return new ArrayList<>(summaries.values());
    }

    @Transactional
    public List<MessageDtos.MessageDto> getConversationMessages(String conversationKey, Long viewerId) {
        List<Message> messages = messageRepository.findByConversationKey(conversationKey);
        if (!messages.isEmpty()) {
            Message sample = messages.get(0);
            if (!sample.getSender().getId().equals(viewerId) && !sample.getRecipient().getId().equals(viewerId)) {
                throw new ForbiddenException("You do not have access to this conversation.");
            }
            messageRepository.markConversationAsRead(conversationKey, viewerId, Instant.now());
        } else {
            // Verify key encodes viewerId even if empty
            if (!keyContainsUser(conversationKey, viewerId)) {
                throw new ForbiddenException("You do not have access to this conversation.");
            }
        }
        return messages.stream().map(dtoMapper::toMessageDto).toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return messageRepository.countByRecipientIdAndReadFalse(userId);
    }

    private boolean keyContainsUser(String key, Long userId) {
        if (key == null || userId == null) return false;
        String[] parts = key.split("-");
        String uidStr = String.valueOf(userId);
        return (parts.length == 3 && (parts[1].equals(uidStr) || parts[2].equals(uidStr)))
                || (parts.length == 4 && (parts[2].equals(uidStr) || parts[3].equals(uidStr)));
    }
}
