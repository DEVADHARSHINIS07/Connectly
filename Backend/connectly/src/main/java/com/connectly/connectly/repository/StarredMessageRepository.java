package com.connectly.connectly.repository;

import com.connectly.connectly.entity.StarredMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StarredMessageRepository extends JpaRepository<StarredMessage, Long> {
    Optional<StarredMessage> findByUserIdAndMessageId(Long userId, Long messageId);
    List<StarredMessage> findByUserIdOrderByCreatedAtDesc(Long userId);
}
