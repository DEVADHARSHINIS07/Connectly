
package com.connectly.connectly.service;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.entity.UserDevice;

import com.connectly.connectly.repository.UserDeviceRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class DeviceSecurityService {

    private final UserDeviceRepository deviceRepository;
    private final EmailService emailService;

    public DeviceSecurityService(
            UserDeviceRepository deviceRepository,
            EmailService emailService) {

        this.deviceRepository = deviceRepository;
        this.emailService = emailService;
    }

    @Transactional
    public void validateAndRegisterDevice(
            User user,
            String deviceId) {

        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException(
                    "Device ID is required"
            );
        }

        Long userId = user.getId();

        UserDevice activeDevice =
                deviceRepository.findByUser_IdAndActiveTrue(userId)
                        .orElse(null);

        // First device login
        if (activeDevice == null) {

            UserDevice newDevice = new UserDevice();

            newDevice.setUser(user);
            newDevice.setDeviceId(deviceId);
            newDevice.setDeviceName("Registered Device");
            newDevice.setActive(true);
            newDevice.setLastLoginAt(LocalDateTime.now());

            deviceRepository.save(newDevice);
            return;
        }

        // Same registered device
        if (activeDevice.getDeviceId().equals(deviceId)) {

            activeDevice.setLastLoginAt(
                    LocalDateTime.now()
            );

            deviceRepository.save(activeDevice);
            return;
        }

        // Different device attempt
        try {
            emailService.sendNewDeviceLoginAlert(
                    user.getEmail()
            );
        } catch (Exception exception) {
            // Login remains blocked even if alert delivery fails.
        }

        throw new IllegalArgumentException(
                "Login blocked. Your account is registered on another device."
        );
    }
}
