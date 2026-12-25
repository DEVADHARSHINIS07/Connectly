
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.OtpVerification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OtpVerificationRepository
        extends JpaRepository<OtpVerification, Long> {

    // Get the latest OTP record for an email
    Optional<OtpVerification> findTopByEmailOrderByCreatedAtDesc(String email);

    // Delete existing OTP records for an email
    void deleteByEmail(String email);
}

