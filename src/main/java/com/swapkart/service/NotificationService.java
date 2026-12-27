package com.swapkart.service;

import com.swapkart.dto.PageResponse;
import com.swapkart.dto.notification.NotificationDto;
import com.swapkart.entity.Notification;
import com.swapkart.entity.User;
import com.swapkart.enums.NotificationType;
import com.swapkart.exception.ForbiddenException;
import com.swapkart.exception.ResourceNotFoundException;
import com.swapkart.mapper.DtoMapper;
import com.swapkart.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final DtoMapper dtoMapper;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional
    public NotificationDto create(User recipient, NotificationType type, String title, String message, String referenceUrl) {
        Notification notification = Notification.builder()
                .user(recipient)
                .type(type)
                .title(title)
                .message(message)
                .referenceUrl(referenceUrl)
                .read(false)
                .build();
        notification = notificationRepository.save(notification);
        NotificationDto dto = dtoMapper.toNotificationDto(notification);
        try {
            messagingTemplate.convertAndSend("/topic/notifications/" + recipient.getId(), dto);
        } catch (Exception ex) {
            log.debug("WebSocket notification push skipped: {}", ex.getMessage());
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> getForUser(Long userId, int page, int size) {
        Page<NotificationDto> result = notificationRepository
                .findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))))
                .map(dtoMapper::toNotificationDto);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> getRecentForUser(Long userId) {
        return notificationRepository.findTop10ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(dtoMapper::toNotificationDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationDto markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!notification.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You cannot modify this notification.");
        }
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return dtoMapper.toNotificationDto(notification);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return notificationRepository.markAllReadForUser(userId, Instant.now());
    }
}
