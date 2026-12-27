package com.connectly.connectly.service;

import com.connectly.connectly.entity.DeviceSession;
import com.connectly.connectly.entity.OtpVerification;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.*;
import com.connectly.connectly.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {
    public record SessionInfo(Long id, String deviceName, String deviceType, LocalDateTime lastLoginAt, boolean current) {}

    private final UserRepository users;
    private final DeviceSessionRepository sessions;
    private final OtpVerificationRepository otps;
    private final UserKeyRepository keys;
    private final StoryService stories;
    private final ProfileService profiles;
    private final PasswordEncoder encoder;
    private final EmailService email;
    private final AttemptLimiter limiter;
    private final JwtTokenProvider jwt;
    private final SecureRandom random = new SecureRandom();

    public AccountService(UserRepository users, DeviceSessionRepository sessions, OtpVerificationRepository otps,
                          UserKeyRepository keys, StoryService stories, ProfileService profiles,
                          PasswordEncoder encoder, EmailService email, AttemptLimiter limiter, JwtTokenProvider jwt) {
        this.users = users;
        this.sessions = sessions;
        this.otps = otps;
        this.keys = keys;
        this.stories = stories;
        this.profiles = profiles;
        this.encoder = encoder;
        this.email = email;
        this.limiter = limiter;
        this.jwt = jwt;
    }

    private User user(String address) {
        return users.findByEmail(address).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new IllegalArgumentException("Password must be 8 to 72 characters");
        }
    }

    private void verifyPassword(User user, String password) {
        String key = "password:" + user.getId();
        limiter.check(key, 5);
        if (password == null || !encoder.matches(password, user.getPassword())) {
            limiter.record(key, Duration.ofMinutes(15));
            throw new IllegalArgumentException("Current password is incorrect");
        }
        limiter.clear(key);
    }

    private void endSessions(User user, Long keepSessionId) {
        List<DeviceSession> all = sessions.findByUser(user).stream()
                .filter(s -> !s.getId().equals(keepSessionId)).toList();
        sessions.deleteAll(all);
    }

    public Long sessionId(String authorizationHeader) {
        return jwt.getSessionIdFromToken(authorizationHeader.substring(7));
    }

    @Transactional(readOnly = true)
    public List<SessionInfo> sessions(String address, Long currentId) {
        return sessions.findByUserAndActiveTrue(user(address)).stream()
                .map(s -> new SessionInfo(s.getId(), s.getDeviceName(), s.getDeviceType(), s.getLastLoginAt(),
                        s.getId().equals(currentId)))
                .toList();
    }

    /** Deleting the row lets the same or a new device log in again. */
    @Transactional
    public void logout(String address, Long sessionId) {
        User me = user(address);
        DeviceSession session = sessions.findById(sessionId)
                .filter(s -> s.getUser().getId().equals(me.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Session not found"));
        sessions.delete(session);
    }

    @Transactional
    public void changePassword(String address, String current, String next, Long currentSessionId) {
        User me = user(address);
        verifyPassword(me, current);
        validatePassword(next);
        me.setPassword(encoder.encode(next));
        endSessions(me, currentSessionId);
    }

    /** Always succeeds from the caller's view, so it does not reveal which emails exist. */
    @Transactional
    public void forgotPassword(String address) {
        String normalized = address == null ? "" : address.trim().toLowerCase();
        limiter.check("reset:" + normalized, 3);
        limiter.record("reset:" + normalized, Duration.ofMinutes(15));
        users.findByEmail(normalized).filter(u -> u.isEnabled() && u.isEmailVerified()).ifPresent(u -> {
            String otp = String.format("%06d", random.nextInt(1_000_000));
            OtpVerification verification = new OtpVerification();
            verification.setEmail(normalized);
            verification.setOtpHash(encoder.encode(otp));
            verification.setExpiryTime(LocalDateTime.now().plusMinutes(5));
            otps.deleteByEmail(normalized);
            otps.save(verification);
            email.sendPasswordResetOtp(normalized, otp);
        });
    }

    // noRollbackFor keeps the failed-attempt counter saved.
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void resetPassword(String address, String otp, String next) {
        validatePassword(next);
        String normalized = address == null ? "" : address.trim().toLowerCase();
        IllegalArgumentException invalid = new IllegalArgumentException("Invalid or expired OTP");
        User me = users.findByEmail(normalized).filter(u -> u.isEnabled() && u.isEmailVerified())
                .orElseThrow(() -> invalid);
        OtpVerification v = otps.findTopByEmailOrderByCreatedAtDesc(normalized).orElseThrow(() -> invalid);
        if (v.isVerified() || v.getExpiryTime().isBefore(LocalDateTime.now()) || v.getAttempts() >= 5) throw invalid;
        v.setAttempts(v.getAttempts() + 1);
        if (otp == null || !encoder.matches(otp, v.getOtpHash())) throw invalid;
        v.setVerified(true);
        me.setPassword(encoder.encode(next));
        endSessions(me, null);
        limiter.clear("login:" + normalized);
    }

    /** Anonymises the account. Messages stay for the other participant. */
    @Transactional
    public void deleteAccount(String address, String password) {
        User me = user(address);
        verifyPassword(me, password);
        stories.deleteAllOf(me.getId());
        profiles.removeAvatar(me);
        keys.findByUserIdAndActiveTrue(me.getId()).forEach(k -> k.setActive(false));
        otps.deleteByEmail(me.getEmail());
        endSessions(me, null);
        me.setName("Deleted user");
        me.setEmail("deleted-" + me.getId() + "@deleted.invalid");
        me.setPassword(encoder.encode(UUID.randomUUID().toString()));
        me.setConnectId(null);
        me.setAbout(null);
        me.setEnabled(false);
        me.setOnline(false);
    }
}
