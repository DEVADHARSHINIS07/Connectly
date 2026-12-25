package com.connectly.connectly.repository;
import com.connectly.connectly.entity.ConversationPinnedMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface ConversationPinnedMessageRepository extends JpaRepository<ConversationPinnedMessage,Long> {
 List<ConversationPinnedMessage> findByConversation_IdOrderByPinnedAtDesc(Long conversationId);
 Optional<ConversationPinnedMessage> findByConversation_IdAndMessage_Id(Long conversationId, Long messageId);
}
