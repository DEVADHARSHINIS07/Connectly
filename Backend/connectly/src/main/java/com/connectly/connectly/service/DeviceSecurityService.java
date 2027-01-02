package com.connectly.connectly.service;

import com.connectly.connectly.entity.DeviceSession;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.DeviceSessionRepository;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class DeviceSecurityService {

    private final DeviceSessionRepository sessions;
    private final UserRepository users;

    public DeviceSecurityService(
            DeviceSessionRepository sessions,
            UserRepository users
    ) {
        this.sessions = sessions;
        this.users = users;
    }

    /**
     * Allows only one active device per account.
     * A different device must wait until the current device logs out.
     */
    @Transactional
    public DeviceSession registerOrValidateDevice(
            User suppliedUser,
            String deviceId,
            String deviceName,
            String deviceType
    ) {
        if (suppliedUser == null || suppliedUser.getId() == null) {
            throw new IllegalArgumentException("Invalid user");
        }

        if (deviceId == null || deviceId.isBlank() || deviceId.length() > 150) {
            throw new IllegalArgumentException("Invalid device ID");
        }

        User user = users.findByIdForUpdate(suppliedUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        List<DeviceSession> activeSessions =
                sessions.findByUserAndActiveTrue(user);

        for (DeviceSession active : activeSessions) {
            if (!deviceId.equals(active.getDeviceId())) {
                throw new IllegalStateException(
                        "Account is already logged in on another device. Please log out from that device first."
                );
            }
        }

        // Same device: reuse its active session instead of creating another one.
        if (!activeSessions.isEmpty()) {
            DeviceSession existing = activeSessions.get(0);
            existing.setLastLoginAt(LocalDateTime.now());
            if (deviceName != null && !deviceName.isBlank()) {
                existing.setDeviceName(deviceName);
            }
            if (deviceType != null && !deviceType.isBlank()) {
                existing.setDeviceType(deviceType);
            }
            return sessions.saveAndFlush(existing);
        }

        // No active session: remove this device's old inactive row if present.
        sessions.deleteByDeviceId(deviceId);
        sessions.flush();

        DeviceSession next = new DeviceSession();
        next.setUser(user);
        next.setDeviceId(deviceId);
        next.setDeviceName(
                deviceName == null || deviceName.isBlank()
                        ? "Unknown device" : deviceName
        );
        next.setDeviceType(
                deviceType == null || deviceType.isBlank()
                        ? "Unknown" : deviceType
        );
        next.setActive(true);
        next.setLastLoginAt(LocalDateTime.now());

        return sessions.saveAndFlush(next);
    }
    @Transactional(readOnly = true)
    public boolean isDeviceAuthorized(Long userId, String deviceId) {
        if (userId == null || deviceId == null) {
            return false;
        }

        return sessions.findByDeviceIdAndActiveTrue(deviceId)
                .map(s -> s.getUser().getId().equals(userId))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isSessionAuthorized(Long sessionId, String email) {
        if (sessionId == null || email == null) {
            return false;
        }

        return sessions.findByIdAndActiveTrue(sessionId)
                .map(s -> s.getUser().getEmail()
                        .equalsIgnoreCase(email))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<DeviceSession> getActiveDevices(User user) {
        return sessions.findByUserAndActiveTrue(user);
    }

    @Transactional
    public void revokeDevice(User user, String deviceId) {
        DeviceSession device = sessions
                .findByDeviceIdAndActiveTrue(deviceId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Active device not found"));

        if (!device.getUser().getId().equals(user.getId())) {
            throw new IllegalStateException(
                    "Cannot revoke another user's device"
            );
        }

        device.setActive(false);
        device.setRevokedAt(LocalDateTime.now());
        sessions.save(device);
    }
}