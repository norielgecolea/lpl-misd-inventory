package org.lpu.nors.codes.asset.identity.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.lpu.nors.codes.asset.config.JwtProperties;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.secretKey = Keys.hmacShaKeyFor(padIfNeeded(secretBytes(jwtProperties.getSecret())));
    }

    public String generateToken(UserAccount user) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("role", user.getRole().name())
                .claim("uid", user.getId().toString())
                .claim("sv", user.getSessionVersion())
                .issuedAt(new Date(now))
                .expiration(new Date(now + jwtProperties.getExpirationMs()))
                .signWith(secretKey)
                .compact();
    }

    public boolean isTokenValid(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public UUID extractUserId(String token) {
        String uid = parseClaims(token).get("uid", String.class);
        if (uid == null || uid.isBlank()) {
            return null;
        }
        return UUID.fromString(uid);
    }

    public int extractSessionVersion(String token) {
        Object version = parseClaims(token).get("sv");
        if (version instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private static byte[] secretBytes(String secret) {
        String material = secret == null || secret.isBlank()
                ? "dev-only-change-this-secret-key-32b"
                : secret;
        return material.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] padIfNeeded(byte[] keyBytes) {
        if (keyBytes.length >= 32) {
            return keyBytes;
        }
        byte[] padded = new byte[32];
        System.arraycopy(keyBytes, 0, padded, 0, keyBytes.length);
        return padded;
    }
}
