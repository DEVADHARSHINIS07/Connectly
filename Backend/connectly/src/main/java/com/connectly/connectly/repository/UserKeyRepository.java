package com.connectly.connectly.repository;

import com.connectly.connectly.entity.UserKey;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserKeyRepository extends JpaRepository<UserKey, Long> {
    Optional<UserKey> findFirstByUserIdAndActiveTrueOrderByIdDesc(Long userId);
    List<UserKey> findByUserIdAndActiveTrue(Long userId);
}
