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
     * Every successful login creates a fresh session ID.
     *
     * Previous sessions are revoked. A new JWT receives the new session ID.
     * Old JWTs cannot become valid again because their session rows are deleted.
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

        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("Device ID is required");
        }

        if (deviceId.length() > 150) {
            throw new IllegalArgumentException("Invalid device ID");
        }

        // Serialize logins for the same account.
        User user = users.findByIdForUpdate(suppliedUser.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        // Revoke the existing session(s).
        sessions.revokeAllActiveSessions(user.getId());

        /*
         * Device ID has a unique database constraint.
         * Delete its old row so that this login receives a NEW session ID.
         */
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