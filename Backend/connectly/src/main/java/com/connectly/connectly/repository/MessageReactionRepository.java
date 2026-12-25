package com.connectly.connectly.repository;

import com.connectly.connectly.entity.MessageReaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MessageReactionRepository extends JpaRepository<MessageReaction, Long> {
    List<MessageReaction> findByMessage_Id(Long messageId);
    Optional<MessageReaction> findByMessage_IdAndUser_IdAndEmoji(Long messageId, Long userId, String emoji);
    void deleteByMessage_IdAndUser_IdAndEmoji(Long messageId, Long userId, String emoji);
    void deleteByMessage_Id(Long messageId);
}
