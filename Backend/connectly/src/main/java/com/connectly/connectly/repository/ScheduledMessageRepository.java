package com.connectly.connectly.repository;
import com.connectly.connectly.entity.ScheduledMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
public interface ScheduledMessageRepository extends JpaRepository<ScheduledMessage,Long> {
 @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"sender", "conversation"})
 List<ScheduledMessage> findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(String status, LocalDateTime now);
 List<ScheduledMessage> findBySender_IdAndStatusOrderByScheduledAtAsc(Long senderId, String status);
 List<ScheduledMessage> findBySender_IdOrderByScheduledAtAsc(Long senderId);
 java.util.Optional<ScheduledMessage> findByIdAndSender_Id(Long id, Long senderId);
}
