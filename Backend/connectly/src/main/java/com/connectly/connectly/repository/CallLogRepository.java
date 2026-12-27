package com.connectly.connectly.repository;

import com.connectly.connectly.entity.CallLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;

public interface CallLogRepository extends JpaRepository<CallLog, Long> {
    @Query("SELECT c FROM CallLog c WHERE c.callerId = :userId OR c.calleeId = :userId ORDER BY c.startedAt DESC LIMIT 100")
    List<CallLog> history(@Param("userId") Long userId);

    @Query("SELECT COUNT(c) > 0 FROM CallLog c WHERE (c.callerId = :userId OR c.calleeId = :userId) AND c.status IN :statuses")
    boolean isBusy(@Param("userId") Long userId, @Param("statuses") java.util.Collection<CallLog.Status> statuses);

    List<CallLog> findByStatusAndStartedAtBefore(CallLog.Status status, LocalDateTime before);
}
