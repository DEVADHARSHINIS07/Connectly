
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.Message;
import com.connectly.connectly.entity.MessageStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    // Get all messages in a conversation
    List<Message> findByConversation_IdOrderBySentAtAsc(
            Long conversationId
    );

    // Get latest message in a conversation
    Optional<Message> findTopByConversation_IdOrderBySentAtDesc(
            Long conversationId
    );

    // Get incoming messages with a particular status
    List<Message> findByConversation_IdAndSender_IdNotAndStatus(
            Long conversationId,
            Long receiverId,
            MessageStatus status
    );

    // Get messages that are not deleted for everyone
    List<Message> findByConversation_IdAndDeletedForEveryoneFalseOrderBySentAtAsc(
            Long conversationId
    );

    List<Message> findByConversation_IdAndDeletedForEveryoneFalseOrderBySentAtDesc(
            Long conversationId
    );

    List<Message> findByExpiresAtLessThanEqual(LocalDateTime now);

    @Query("""
        SELECT m FROM Message m
        WHERE m.conversation.id = :conversationId
          AND (:clearedAt IS NULL OR m.sentAt > :clearedAt)
          AND NOT EXISTS (
              SELECT h.id FROM MessageHiddenForUser h
              WHERE h.message.id = m.id AND h.user.id = :userId
          )
        ORDER BY m.sentAt ASC
        """)
    List<Message> findVisibleMessagesUnpaged(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId,
            @Param("clearedAt") LocalDateTime clearedAt);

    @Query("""
        SELECT m FROM Message m
        WHERE m.conversation.id = :conversationId
          AND (:clearedAt IS NULL OR m.sentAt > :clearedAt)
          AND NOT EXISTS (
              SELECT h.id FROM MessageHiddenForUser h
              WHERE h.message.id = m.id AND h.user.id = :userId
          )
        """)
    Page<Message> findVisibleMessages(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId,
            @Param("clearedAt") LocalDateTime clearedAt,
            Pageable pageable);

    @Query("""
        SELECT m FROM Message m
        WHERE m.conversation.id = :conversationId
          AND m.deletedForEveryone = false
          AND LOWER(m.content) LIKE LOWER(CONCAT('%', :keyword, '%'))
          AND (:fromDate IS NULL OR m.sentAt >= :fromDate)
          AND (:toDate IS NULL OR m.sentAt <= :toDate)
          AND (:clearedAt IS NULL OR m.sentAt > :clearedAt)
          AND NOT EXISTS (
              SELECT h.id FROM MessageHiddenForUser h
              WHERE h.message.id = m.id AND h.user.id = :userId
          )
        """)
    Page<Message> searchVisibleMessages(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            @Param("clearedAt") LocalDateTime clearedAt,
            Pageable pageable);
}

