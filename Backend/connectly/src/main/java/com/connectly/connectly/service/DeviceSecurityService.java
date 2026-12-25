
package com.connectly.connectly.service;

import com.connectly.connectly.entity.DeviceSession;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.DeviceSessionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DeviceSecurityService {

    private final DeviceSessionRepository deviceSessionRepository;

    public DeviceSecurityService(
            DeviceSessionRepository deviceSessionRepository) {

        this.deviceSessionRepository = deviceSessionRepository;
    }

    // Register first device or validate existing device
    @Transactional
    public DeviceSession registerOrValidateDevice(
            User user,
            String deviceId,
            String deviceName,
            String deviceType) {

        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException(
                    "Device ID is required"
            );
        }

        DeviceSession existingDevice =
                deviceSessionRepository
                        .findByDeviceId(deviceId)
                        .orElse(null);

        if (existingDevice != null) {

            if (!existingDevice.getUser().getId()
                    .equals(user.getId())) {

                throw new IllegalStateException(
                        "Device is registered to another account"
                );
            }

            if (!existingDevice.isActive()) {
                throw new IllegalStateException(
                        "Device session has been revoked"
                );
            }

            existingDevice.setLastLoginAt(
                    LocalDateTime.now()
            );

            return deviceSessionRepository.save(existingDevice);
        }

        List<DeviceSession> activeDevices =
                deviceSessionRepository
                        .findByUserAndActiveTrue(user);

        if (!activeDevices.isEmpty()) {
            throw new IllegalStateException(
                    "Your account is already registered on another device"
            );
        }

        DeviceSession newDevice = new DeviceSession();

        newDevice.setUser(user);
        newDevice.setDeviceId(deviceId);
        newDevice.setDeviceName(deviceName);
        newDevice.setDeviceType(deviceType);
        newDevice.setActive(true);

        return deviceSessionRepository.save(newDevice);
    }

    // Check device authorization
    @Transactional(readOnly = true)
    public boolean isDeviceAuthorized(
            Long userId,
            String deviceId) {

        if (userId == null || deviceId == null) {
            return false;
        }

        return deviceSessionRepository
                .findByDeviceIdAndActiveTrue(deviceId)
                .map(session ->
                        session.getUser().getId().equals(userId))
                .orElse(false);
    }

    // Get active devices
    @Transactional(readOnly = true)
    public List<DeviceSession> getActiveDevices(User user) {

        return deviceSessionRepository
                .findByUserAndActiveTrue(user);
    }

    // Revoke device
    @Transactional
    public void revokeDevice(User user, String deviceId) {

        DeviceSession device =
                deviceSessionRepository
                        .findByDeviceIdAndActiveTrue(deviceId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Active device not found"
                                ));

        if (!device.getUser().getId().equals(user.getId())) {
            throw new IllegalStateException(
                    "Cannot revoke another user's device"
            );
        }

        device.setActive(false);
        device.setRevokedAt(LocalDateTime.now());

        deviceSessionRepository.save(device);
    }

    @Transactional(readOnly = true)
    public boolean isSessionAuthorized(
            Long sessionId,
            String email) {

        if (sessionId == null || email == null) {
            return false;
        }

        return deviceSessionRepository
                .findByIdAndActiveTrue(sessionId)
                .map(session ->
                        session.getUser().getEmail().equalsIgnoreCase(email))
                .orElse(false);
    }

}
