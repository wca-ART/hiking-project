package com.hiking.afw.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 签发与校验。access 2 小时，refresh 7 天（params.md）。
 * 密钥从配置 hiking.jwt.secret 读，生产环境必须用环境变量覆盖，且至少 32 字节。
 */
@Service
public class JwtService {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_TYPE = "type";
    public static final String CLAIM_USERNAME = "username";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtService(@Value("${hiking.jwt.secret}") String secret,
                      @Value("${hiking.jwt.access-ttl-min:120}") long accessTtlMin,
                      @Value("${hiking.jwt.refresh-ttl-days:7}") long refreshTtlDays) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("hiking.jwt.secret 至少 32 字节，请在配置里给足够长的密钥");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = Duration.ofMinutes(accessTtlMin);
        this.refreshTtl = Duration.ofDays(refreshTtlDays);
    }

    public String issueAccess(Long userId, String username, String role) {
        return build(userId, username, role, "access", accessTtl);
    }

    public String issueRefresh(Long userId, String username, String role) {
        return build(userId, username, role, "refresh", refreshTtl);
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private String build(Long userId, String username, String role, String type, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TYPE, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }
}