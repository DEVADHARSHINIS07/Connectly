
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByConnectId(String connectId);

    boolean existsByConnectId(String connectId);

    List<User> findByNameContainingIgnoreCaseOrConnectIdContainingIgnoreCase(
            String name,
            String connectId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query("UPDATE User u SET u.online = false WHERE u.online = true")
    int resetAllOnlineStatuses();
}
