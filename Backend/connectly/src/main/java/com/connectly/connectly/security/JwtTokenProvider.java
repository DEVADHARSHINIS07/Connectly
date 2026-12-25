
package com.connectly.connectly.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
public class JwtTokenProvider {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration}")
    private long jwtExpiration;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    // Generate device-bound JWT
    public String generateToken(String email, Long sessionId) {

        Date now = new Date();

        Date expiryDate = new Date(
                now.getTime() + jwtExpiration
        );

        return Jwts.builder()
                .subject(email)
                .claim("sid", sessionId)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    // Extract email
    public String getEmailFromToken(String token) {

        return getClaims(token).getSubject();
    }

    // Extract device session ID
    public Long getSessionIdFromToken(String token) {

        Number sessionId = getClaims(token).get("sid", Number.class);

        return sessionId != null ? sessionId.longValue() : null;
    }

    // Validate JWT signature and expiration
    public boolean validateToken(String token) {

        try {
            getClaims(token);
            return true;

        } catch (Exception exception) {
            return false;
        }
    }

    // Parse and verify JWT
    private Claims getClaims(String token) {

        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
