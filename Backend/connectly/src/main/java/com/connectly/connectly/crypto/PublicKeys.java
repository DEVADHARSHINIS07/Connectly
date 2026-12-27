package com.connectly.connectly.crypto;

import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HexFormat;

public final class PublicKeys {
    private PublicKeys() {}

    /** Accepts a base64 SPKI ECDH P-256 public key and returns its SHA-256 fingerprint. */
    public static String fingerprint(String base64Spki) {
        try {
            byte[] der = Base64.getDecoder().decode(base64Spki);
            ECPublicKey key = (ECPublicKey) KeyFactory.getInstance("EC")
                    .generatePublic(new X509EncodedKeySpec(der));
            if (key.getParams().getCurve().getField().getFieldSize() != 256) throw new IllegalArgumentException();
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(der));
        } catch (Exception ex) {
            throw new IllegalArgumentException("publicKey must be a base64 SPKI ECDH P-256 public key");
        }
    }
}
