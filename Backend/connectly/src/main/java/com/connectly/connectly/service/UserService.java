
package com.connectly.connectly.service;

import com.connectly.connectly.dto.OtpVerificationRequest;

import com.connectly.connectly.dto.LoginRequest;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final EmailService emailService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            OtpService otpService,
            EmailService emailService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
        this.emailService = emailService;
    }

    public User registerUser(User user) {

        if (userRepository.existsByEmail(user.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already registered!");
        }

        if (userRepository.existsByPhone(user.getPhone())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Phone number already registered!");
        }

        user.setPassword(passwordEncoder.encode(user.getPassword()));

        String otp = otpService.generateOtp();

        user.setOtp(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(5));

        User savedUser = userRepository.save(user);

        emailService.sendEmail(
                savedUser.getEmail(),
                "Connectly Email Verification OTP",
                "Your Connectly OTP is: " + otp
                        + "\nThis OTP expires in 5 minutes."
        );

        return savedUser;
    }

    public User loginUser(LoginRequest request) {

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"));

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password");
        }

        return user;
    }
    public String verifyOtp(OtpVerificationRequest request) {

    User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            ));

    if (user.isVerified()) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Email already verified"
        );
    }

    if (user.getOtp() == null ||
            !user.getOtp().equals(request.getOtp())) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid OTP"
        );
    }

    if (user.getOtpExpiry() == null ||
            LocalDateTime.now().isAfter(user.getOtpExpiry())) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "OTP expired. Please request a new OTP."
        );
    }

    user.setVerified(true);
    user.setOtp(null);
    user.setOtpExpiry(null);

    userRepository.save(user);

    return "Email verified successfully!";
    }
}
