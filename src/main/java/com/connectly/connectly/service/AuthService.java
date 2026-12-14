
package com.connectly.connectly.service;

import com.connectly.connectly.dto.AuthResponse;
import com.connectly.connectly.dto.LoginRequest;
import com.connectly.connectly.dto.OtpRequest;
import com.connectly.connectly.dto.RegisterRequest;

import com.connectly.connectly.entity.OtpVerification;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.OtpVerificationRepository;
import com.connectly.connectly.repository.UserRepository;
import com.connectly.connectly.security.JwtTokenProvider;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OtpVerificationRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailService emailService;
    private final DeviceSecurityService deviceSecurityService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.otp.expiration:300000}")
    private long otpExpiration;

    @Value("${app.otp.max-attempts:5}")
    private int maxAttempts;

    public AuthService(
            UserRepository userRepository,
            OtpVerificationRepository otpRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            EmailService emailService,
            DeviceSecurityService deviceSecurityService) {

        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.emailService = emailService;
        this.deviceSecurityService = deviceSecurityService;
    }

    // =====================================
    // REGISTER
    // =====================================

    @Transactional
    public String register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(
                    "Email is already registered"
            );
        }

        User user = new User();

        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(
                passwordEncoder.encode(request.password())
        );

        user.setConnectId(generateConnectId());
        user.setEmailVerified(false);
        user.setEnabled(true);

        userRepository.save(user);

        sendNewOtp(email);

        return "Registration successful. Please verify your email using the OTP.";
    }

    // =====================================
    // GENERATE UNIQUE CONNECT ID
    // =====================================

    private String generateConnectId() {

        String connectId;

        do {
            int number = 100000 + secureRandom.nextInt(900000);
            connectId = "CON" + number;

        } while (userRepository.existsByConnectId(connectId));

        return connectId;
    }

    // =====================================
    // SEND OTP
    // =====================================

    private void sendNewOtp(String email) {

        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1000000)
        );

        OtpVerification verification = new OtpVerification();

        verification.setEmail(email);
        verification.setOtpHash(passwordEncoder.encode(otp));
        verification.setExpiryTime(
                LocalDateTime.now().plusNanos(
                        otpExpiration * 1_000_000
                )
        );
        verification.setVerified(false);
        verification.setAttempts(0);

        otpRepository.deleteByEmail(email);
        otpRepository.save(verification);

        emailService.sendOtpEmail(email, otp);
    }

    // =====================================
    // VERIFY EMAIL OTP
    // =====================================

    @Transactional
    public String verifyEmailOtp(OtpRequest request) {

        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        OtpVerification verification =
                otpRepository.findTopByEmailOrderByCreatedAtDesc(email)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "OTP not found. Please register again."
                                )
                        );

        if (verification.isVerified()) {
            throw new IllegalArgumentException(
                    "OTP already used"
            );
        }

        if (verification.getExpiryTime().isBefore(
                LocalDateTime.now())) {

            throw new IllegalArgumentException(
                    "OTP expired. Please request a new OTP."
            );
        }

        if (verification.getAttempts() >= maxAttempts) {
            throw new IllegalArgumentException(
                    "Maximum OTP attempts exceeded"
            );
        }

        verification.setAttempts(
                verification.getAttempts() + 1
        );

        if (!passwordEncoder.matches(
                request.otp(),
                verification.getOtpHash())) {

            otpRepository.save(verification);

            throw new IllegalArgumentException(
                    "Invalid OTP"
            );
        }

        verification.setVerified(true);
        user.setEmailVerified(true);

        otpRepository.save(verification);
        userRepository.save(user);

        return "Email verified successfully. You can now log in.";
    }

    // =====================================
    // LOGIN
    // =====================================

    @Transactional
    public AuthResponse login(
            LoginRequest request,
            String deviceId) {

        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid email or password"
                        )
                );

        if (!passwordEncoder.matches(
                request.password(),
                user.getPassword())) {

            throw new IllegalArgumentException(
                    "Invalid email or password"
            );
        }

        if (!user.isEmailVerified()) {
            throw new IllegalArgumentException(
                    "Please verify your email before login"
            );
        }

        if (!user.isEnabled()) {
            throw new IllegalArgumentException(
                    "Your account is disabled"
            );
        }

        deviceSecurityService.validateAndRegisterDevice(
                user,
                deviceId
        );

        String token = jwtTokenProvider.generateToken(
                user.getEmail()
        );

        return new AuthResponse(
                token,
                "Bearer",
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getConnectId()
        );
    }
}
