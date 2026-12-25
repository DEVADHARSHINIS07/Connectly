
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.UserDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserDeviceRepository
        extends JpaRepository<UserDevice, Long> {

    Optional<UserDevice> findByUser_IdAndActiveTrue(Long userId);

    Optional<UserDevice> findByUser_IdAndDeviceId(
            Long userId, String deviceId
    );

    List<UserDevice> findByUser_Id(Long userId);

    boolean existsByUser_IdAndDeviceIdAndActiveTrue(
            Long userId, String deviceId
    );
}
