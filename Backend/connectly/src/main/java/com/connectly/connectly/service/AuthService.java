package com.connectly.connectly.service;

import com.connectly.connectly.dto.AuthResponse;
import com.connectly.connectly.dto.LoginRequest;
import com.connectly.connectly.dto.OtpRequest;
import com.connectly.connectly.dto.RegisterRequest;

import com.connectly.connectly.entity.DeviceSession;
import com.connectly.connectly.entity.OtpVerification;
import com.connectly.connectly.entity.User;

import com.connectly.connectly.repository.OtpVerificationRepository;
import com.connectly.connectly.repository.UserRepository;

import com.connectly.connectly.security.JwtTokenProvider;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Duration;

@Service
public class AuthService {

    @Autowired
    private AttemptLimiter attemptLimiter;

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

    // Google Client ID
    @Value("${app.google.client-id:}")
    private String googleClientId;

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

        verification.setOtpHash(
                passwordEncoder.encode(otp)
        );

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
    // RESEND OTP
    // =====================================

    /**
     * Sends a fresh registration OTP, at most once a minute.
     * Does not reveal whether the email exists.
     */

    @Transactional
    public void resendOtp(String address) {

        String email = address == null
                ? ""
                : address.trim().toLowerCase();

        attemptLimiter.check("resend:" + email, 1);

        attemptLimiter.record(
                "resend:" + email,
                Duration.ofSeconds(60)
        );

        userRepository.findByEmail(email)
                .filter(u -> u.isEnabled() && !u.isEmailVerified())
                .ifPresent(u -> sendNewOtp(email));
    }

    // =====================================
    // VERIFY EMAIL OTP
    // =====================================

    @Transactional(noRollbackFor = IllegalArgumentException.class)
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
    // GOOGLE LOGIN
    // =====================================

    /**
     * Signs in with a Google ID token after verifying
     * its signature, audience and expiry.
     */

    @Transactional
    public AuthResponse googleLogin(String idToken, String deviceId) {

        com.google.api.client.googleapis.auth.oauth2.GoogleIdToken token;

        try {

            token = new com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier.Builder(
                    new com.google.api.client.http.javanet.NetHttpTransport(),
                    com.google.api.client.json.gson.GsonFactory.getDefaultInstance()
            )
                    .setAudience(java.util.List.of(googleClientId))
                    .build()
                    .verify(idToken);

        } catch (Exception ex) {

            throw new IllegalArgumentException(
                    "Google sign-in could not be verified"
            );
        }

        if (token == null ||
                !Boolean.TRUE.equals(token.getPayload().getEmailVerified())) {

            throw new IllegalArgumentException(
                    "Google sign-in could not be verified"
            );
        }

        var payload = token.getPayload();

        String email = payload.getEmail()
                .trim()
                .toLowerCase();

        User user = userRepository.findByEmail(email).orElse(null);

        // Google is authoritative only for Gmail and Workspace addresses.
        if (user != null &&
                !email.endsWith("@gmail.com") &&
                payload.getHostedDomain() == null) {

            throw new IllegalArgumentException(
                    "Sign in to this account with your password"
            );
        }

        if (user == null) {

            user = new User();

            String name = payload.get("name") instanceof String n && !n.isBlank()
                    ? n
                    : email.split("@")[0];

            user.setName(
                    name.substring(0, Math.min(name.length(), 100))
            );

            user.setEmail(email);
            user.setConnectId(generateConnectId());
            user.setEnabled(true);
        }

        if (!user.isEnabled()) {

            throw new IllegalArgumentException(
                    "Your account is disabled"
            );
        }

        if (!user.isEmailVerified()) {

            // Drop any password set by someone who never proved
            // they own this email.
            user.setPassword(
                    passwordEncoder.encode(
                            java.util.UUID.randomUUID().toString()
                    )
            );

            user.setEmailVerified(true);
        }

        userRepository.save(user);

        DeviceSession session =
                deviceSecurityService.registerOrValidateDevice(
                        user,
                        deviceId,
                        "Unknown device",
                        "Unknown"
                );

        return new AuthResponse(
                jwtTokenProvider.generateToken(
                        user.getEmail(),
                        session.getId()
                ),
                "Bearer",
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getConnectId()
        );
    }

    // =====================================
    // NORMAL LOGIN
    // SINGLE-DEVICE SECURITY
    // =====================================

    public AuthResponse login(
            LoginRequest request,
            String deviceId) {

        String limitKey =
                "login:" + request.email().trim().toLowerCase();

        attemptLimiter.check(limitKey, 5);

        // 1. Find user

        String email = request.email()
                .trim()
                .toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid email or password"
                        )
                );

        // 2. Validate password

        if (!passwordEncoder.matches(
                request.password(),
                user.getPassword())) {

            attemptLimiter.record(
                    limitKey,
                    Duration.ofMinutes(15)
            );

            throw new IllegalArgumentException(
                    "Invalid email or password"
            );
        }

        attemptLimiter.clear(limitKey);

        // 3. Check email verification

        if (!user.isEmailVerified()) {

            throw new IllegalArgumentException(
                    "Please verify your email before login"
            );
        }

        // 4. Check account status

        if (!user.isEnabled()) {

            throw new IllegalArgumentException(
                    "Your account is disabled"
            );
        }

        // 5. Register or validate device

        DeviceSession deviceSession =
                deviceSecurityService.registerOrValidateDevice(
                        user,
                        deviceId,
                        "Unknown device",
                        "Unknown"
                );

        // 6. Generate device-bound JWT

        String token = jwtTokenProvider.generateToken(
                user.getEmail(),
                deviceSession.getId()
        );

        // 7. Return authentication response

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
