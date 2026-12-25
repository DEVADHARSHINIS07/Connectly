package com.connectly.connectly.repository;

import com.connectly.connectly.entity.MessageAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MessageAttachmentRepository extends JpaRepository<MessageAttachment, Long> {
    List<MessageAttachment> findByMessage_Id(Long messageId);
    Optional<MessageAttachment> findByIdAndMessage_Conversation_Id(Long id, Long conversationId);
    void deleteByMessage_Id(Long messageId);
}
