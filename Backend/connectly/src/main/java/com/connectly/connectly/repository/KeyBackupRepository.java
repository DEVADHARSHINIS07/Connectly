package com.connectly.connectly.repository;

import com.connectly.connectly.entity.KeyBackup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KeyBackupRepository
        extends JpaRepository<KeyBackup, Long> {

    Optional<KeyBackup> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}