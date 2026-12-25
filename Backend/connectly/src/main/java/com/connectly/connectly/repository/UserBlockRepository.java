package com.connectly.connectly.repository;
import com.connectly.connectly.entity.UserBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface UserBlockRepository extends JpaRepository<UserBlock,Long> {
 boolean existsByBlocker_IdAndBlocked_Id(Long blockerId, Long blockedId);
 Optional<UserBlock> findByBlocker_IdAndBlocked_Id(Long blockerId, Long blockedId);
 List<UserBlock> findByBlocker_Id(Long blockerId);
}
