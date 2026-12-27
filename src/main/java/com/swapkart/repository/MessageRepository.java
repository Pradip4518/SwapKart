package com.swapkart.repository;

import com.swapkart.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("""
            SELECT m FROM Message m
            WHERE m.conversationKey = :key
            ORDER BY m.createdAt ASC, m.id ASC
            """)
    List<Message> findByConversationKey(@Param("key") String key);

    @Query("""
            SELECT m FROM Message m
            WHERE m.sender.id = :userId OR m.recipient.id = :userId
            ORDER BY m.createdAt DESC, m.id DESC
            """)
    List<Message> findAllForUser(@Param("userId") Long userId);

    long countByRecipientIdAndReadFalse(Long recipientId);

    long countByConversationKeyAndRecipientIdAndReadFalse(String conversationKey, Long recipientId);

    @Modifying
    @Query("""
            UPDATE Message m SET m.read = true, m.readAt = :now
            WHERE m.conversationKey = :key AND m.recipient.id = :userId AND m.read = false
            """)
    int markConversationAsRead(@Param("key") String key, @Param("userId") Long userId, @Param("now") Instant now);

    List<Message> findByExchangeRequestIdOrderByCreatedAtAsc(Long exchangeRequestId);
}
