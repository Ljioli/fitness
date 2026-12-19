package com.fitness.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类
 */
@Component
public class JwtUtil {

    @Value("${fitness.jwt.secret}")
    private String secret;

    @Value("${fitness.jwt.expiration-ms}")
    private long expirationMs;

    /** 当前登录用户上下文（简化实现，生产建议用 ThreadLocal） */
    private final ThreadLocal<Long> currentUserId = new ThreadLocal<>();
    private final ThreadLocal<String> currentRole = new ThreadLocal<>();

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String username, String role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("username", username);
        claims.put("role", role);
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    /** 解析并校验令牌，失败抛异常 */
    public Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public Long getUserId(Claims claims) {
        return claims.get("userId", Number.class).longValue();
    }

    public String getRole(Claims claims) {
        return claims.get("role", String.class);
    }

    public void setCurrent(Long userId, String role) {
        currentUserId.set(userId);
        currentRole.set(role);
    }

    public Long getCurrentUserId() {
        return currentUserId.get();
    }

    public String getCurrentRole() {
        return currentRole.get();
    }

    public void clear() {
        currentUserId.remove();
        currentRole.remove();
    }
}
