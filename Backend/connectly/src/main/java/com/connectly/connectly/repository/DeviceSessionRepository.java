package com.connectly.connectly.repository;

import com.connectly.connectly.entity.DeviceSession;
import com.connectly.connectly.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeviceSessionRepository
        extends JpaRepository<DeviceSession, Long> {

    Optional<DeviceSession> findByDeviceId(String deviceId);

    List<DeviceSession> findByUser(User user);

    List<DeviceSession> findByUserAndActiveTrue(User user);

    Optional<DeviceSession> findByDeviceIdAndActiveTrue(String deviceId);

    boolean existsByUserAndActiveTrue(User user);

    Optional<DeviceSession> findByIdAndActiveTrue(Long id);

    @Modifying
    @Query("""
        UPDATE DeviceSession d
        SET d.active = false
        WHERE d.user.id = :userId
          AND d.active = true
    """)
    int revokeAllActiveSessions(@Param("userId") Long userId);

    @Modifying
    @Query("""
        DELETE FROM DeviceSession d
        WHERE d.deviceId = :deviceId
    """)
    int deleteByDeviceId(@Param("deviceId") String deviceId);
}