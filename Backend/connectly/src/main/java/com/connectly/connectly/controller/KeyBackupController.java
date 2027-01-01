package com.connectly.connectly.controller;

import com.connectly.connectly.entity.KeyBackup;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.KeyBackupRepository;
import com.connectly.connectly.repository.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/keys/backup")
public class KeyBackupController {

    public record BackupRequest(
            @NotBlank
            @Size(max = 4096)
            String encryptedPrivateKey,

            @NotBlank
            @Size(max = 128)
            String salt,

            @NotBlank
            @Size(max = 128)
            String nonce,

            Integer version
    ) {}

    public record BackupResponse(
            boolean exists,
            String encryptedPrivateKey,
            String salt,
            String nonce,
            Integer version
    ) {}

    private final KeyBackupRepository backups;
    private final UserRepository users;

    public KeyBackupController(
            KeyBackupRepository backups,
            UserRepository users
    ) {
        this.backups = backups;
        this.users = users;
    }

    @PutMapping
    @Transactional
    public BackupResponse save(
            @Valid @RequestBody BackupRequest request,
            Authentication authentication
    ) {
        User user = users.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        KeyBackup backup = backups.findByUserId(user.getId())
                .orElseGet(KeyBackup::new);

        backup.setUserId(user.getId());
        backup.setEncryptedPrivateKey(request.encryptedPrivateKey());
        backup.setSalt(request.salt());
        backup.setNonce(request.nonce());
        backup.setVersion(
                request.version() == null ? 1 : request.version()
        );

        KeyBackup saved = backups.save(backup);

        return new BackupResponse(
                true,
                saved.getEncryptedPrivateKey(),
                saved.getSalt(),
                saved.getNonce(),
                saved.getVersion()
        );
    }

    @GetMapping
    @Transactional(readOnly = true)
    public BackupResponse get(Authentication authentication) {
        User user = users.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        return backups.findByUserId(user.getId())
                .map(b -> new BackupResponse(
                        true,
                        b.getEncryptedPrivateKey(),
                        b.getSalt(),
                        b.getNonce(),
                        b.getVersion()
                ))
                .orElseGet(() ->
                        new BackupResponse(false, null, null, null, null)
                );
    }

    @DeleteMapping
    @Transactional
    public void delete(Authentication authentication) {
        User user = users.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        backups.deleteByUserId(user.getId());
    }
}