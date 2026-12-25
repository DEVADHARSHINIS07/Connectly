
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.DeviceSession;
import com.connectly.connectly.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;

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
}
