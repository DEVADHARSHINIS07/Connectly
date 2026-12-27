package com.connectly.connectly.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Encrypts message text in the database (AES-256-GCM); the app sees normal text. */
@Converter
public class MessageContentConverter implements AttributeConverter<String, String> {

    private static final String PREFIX = "db1:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecretKeySpec key() throws GeneralSecurityException {
        String secret = System.getenv("DB_ENCRYPTION_KEY");
        if (secret == null || secret.length() < 16) {
            throw new IllegalStateException("Set DB_ENCRYPTION_KEY (at least 16 characters)");
        }
        return new SecretKeySpec(MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.UTF_8)), "AES");
    }

    @Override
    public String convertToDatabaseColumn(String text) {
        if (text == null) return null;
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            byte[] data = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(12 + data.length).put(iv).put(data).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Message encryption failed", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String stored) {
        // Rows saved before this change have no prefix and are returned unchanged.
        if (stored == null || !stored.startsWith(PREFIX)) return stored;
        try {
            byte[] all = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, all, 0, 12));
            return new String(cipher.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Message decryption failed: wrong DB_ENCRYPTION_KEY?", e);
        }
    }
}