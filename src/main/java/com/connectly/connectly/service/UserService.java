
package com.connectly.connectly.service;

import com.connectly.connectly.dto.LoginRequest;
import com.connectly.connectly.dto.OtpVerificationRequest;
import com.connectly.connectly.dto.UserResponse;
import com.connectly.connectly.dto.UserSearchResponse;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;

    private final SecureRandom secureRandom = new SecureRandom();

    // Temporary OTP storage (5-minute expiry)
    private final Map<String, OtpData> otpStorage =
            new ConcurrentHashMap<>();

    public UserService(
            UserRepository userRepository,
            EmailService emailService,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    // 1. User Registration
    @Transactional
    public User registerUser(User user) {

        String email = user.getEmail().trim().toLowerCase();

        if (userRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException(
                    "Email is already registered"
            );
        }

        if (user.getName() == null || user.getName().isBlank()) {
            throw new IllegalArgumentException(
                    "Name is required"
            );
        }

        if (user.getPassword() == null ||
                user.getPassword().length() < 8) {

            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters"
            );
        }

        user.setEmail(email);

        // Encrypt password
        user.setPassword(
                passwordEncoder.encode(user.getPassword())
        );

        // Generate Connect ID
        user.setConnectId(
                "CL" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 8)
                        .toUpperCase()
        );

        // Email verification required
        user.setEmailVerified(false);
        user.setEnabled(true);

        User savedUser = userRepository.save(user);

        // Generate six-digit OTP
        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1000000)
        );

        long expiryTime = System.currentTimeMillis()
                + (5 * 60 * 1000);

        otpStorage.put(
                email,
                new OtpData(otp, expiryTime)
        );

        // Send OTP through Gmail
        emailService.sendOtpEmail(email, otp);

        return savedUser;
    }

    // 2. Verify Email OTP
    @Transactional
    public String verifyOtp(OtpVerificationRequest request) {

        String email = request.getEmail()
                .trim()
                .toLowerCase();

        String enteredOtp = request.getOtp();

        OtpData storedOtp = otpStorage.get(email);

        if (storedOtp == null) {
            throw new IllegalArgumentException(
                    "OTP not found. Please register again."
            );
        }

        if (System.currentTimeMillis() > storedOtp.expiryTime()) {
            otpStorage.remove(email);

            throw new IllegalArgumentException(
                    "OTP has expired"
            );
        }

        if (!storedOtp.otp().equals(enteredOtp)) {
            throw new IllegalArgumentException(
                    "Invalid OTP"
            );
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        user.setEmailVerified(true);

        userRepository.save(user);

        otpStorage.remove(email);

        return "Email verified successfully!";
    }

    // 3. User Login
    @Transactional(readOnly = true)
    public User loginUser(LoginRequest request) {

        String email = request.email()
                .trim()
                .toLowerCase();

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

        return user;
    }

    // 4. Get Current Logged-in User
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getConnectId(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }

    // 5. Search Users by Name or Connect ID
    @Transactional(readOnly = true)
    public List<UserSearchResponse> searchUsers(String query) {

        if (query == null || query.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Search query cannot be empty"
            );
        }

        String search = query.trim();

        return userRepository
                .findByNameContainingIgnoreCaseOrConnectIdContainingIgnoreCase(
                        search,
                        search
                )
                .stream()
                .map(user -> new UserSearchResponse(
                        user.getId(),
                        user.getName(),
                        user.getConnectId()
                ))
                .toList();
    }

    // OTP data
    private record OtpData(
            String otp,
            long expiryTime
    ) {}
}
