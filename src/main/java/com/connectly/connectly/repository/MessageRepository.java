
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageRepository
        extends JpaRepository<Message, Long> {

    // Retrieve conversation messages in chronological order
    List<Message> findByConversation_IdOrderBySentAtAsc(
            Long conversationId
    );

    // Retrieve the latest message
    Optional<Message> findTopByConversation_IdOrderBySentAtDesc(
            Long conversationId
    );
}
