
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.Message;
import com.connectly.connectly.entity.MessageStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByConversation_IdOrderBySentAtAsc(Long conversationId);

    Optional<Message> findTopByConversation_IdOrderBySentAtDesc(Long conversationId);

    List<Message> findByConversation_IdAndSender_IdNotAndStatus(
            Long conversationId,
            Long receiverId,
            MessageStatus status
    );
}
