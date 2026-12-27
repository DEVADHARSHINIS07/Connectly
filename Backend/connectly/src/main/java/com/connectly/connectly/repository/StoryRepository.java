package com.connectly.connectly.repository;

import com.connectly.connectly.entity.Story;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface StoryRepository extends JpaRepository<Story, Long> {
    List<Story> findByOwnerIdInAndExpiresAtAfterOrderByCreatedAtDesc(Collection<Long> ownerIds, LocalDateTime now);
    List<Story> findByExpiresAtLessThanEqual(LocalDateTime now);
    List<Story> findByOwnerId(Long ownerId);
}
