package com.connectly.connectly.crypto;

import java.util.Base64;

/** Wire format: e2ee:v1:{senderKeyId}:{recipientKeyId}:{iv}:{ciphertext} (base64url, no padding). */
public record E2eeEnvelope(long senderKeyId, long recipientKeyId) {
    public static final String PREFIX = "e2ee:v1:";
    public static final int MAX_LENGTH = 8000;

    public static boolean looksEncrypted(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    /** Checks structure only. The server holds no key and cannot decrypt. */
    public static E2eeEnvelope parse(String value) {
        if (!looksEncrypted(value) || value.length() > MAX_LENGTH) throw invalid();
        String[] parts = value.substring(PREFIX.length()).split(":", -1);
        if (parts.length != 4) throw invalid();
        try {
            byte[] iv = Base64.getUrlDecoder().decode(parts[2]);
            byte[] data = Base64.getUrlDecoder().decode(parts[3]);
            // AES-GCM: 12-byte IV, ciphertext always carries a 16-byte tag.
            if (iv.length != 12 || data.length < 16) throw invalid();
            return new E2eeEnvelope(Long.parseLong(parts[0]), Long.parseLong(parts[1]));
        } catch (IllegalArgumentException ex) {
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("A valid end-to-end encrypted message is required");
    }
}
