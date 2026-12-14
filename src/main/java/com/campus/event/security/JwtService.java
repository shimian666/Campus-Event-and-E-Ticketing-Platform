package com.campus.event.security;

import com.campus.event.common.exception.BizException;
import com.campus.event.common.exception.ErrorCode;
import com.campus.event.module.user.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 签发与解析，对齐文档 3.4.1 的载荷：sub=用户 id、username、role、iat、exp。
 *
 * <p>HS256 对称签名，密钥来自 {@code jwt.secret}（环境变量 JWT_SECRET）。
 * 无状态：服务端不存令牌，登出只在前端清令牌并按需写 audit_log。
 *
 * <p>解析失败分两种码：过期返回 20002（前端据此静默跳登录页），
 * 签名不对、格式不对、缺字段一律 20001。
 */
@Service
public class JwtService {

    /** HS256 要求密钥至少 256 位，短密钥在启动时就报错，不留到第一次登录才炸 */
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final long expireSeconds;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expire-seconds:86400}") long expireSeconds) {
        byte[] keyBytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret 至少需要 " + MIN_SECRET_BYTES + " 字节，当前 " + keyBytes.length
                            + " 字节；请设置环境变量 JWT_SECRET");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expireSeconds = expireSeconds;
    }

    /**
     * 签发令牌，登录成功时调用。
     */
    public String issue(LoginUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.id()))
                .claim("username", user.username())
                .claim("role", user.role().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * 验签并还原身份，每个请求在拦截器里调一次。
     *
     * @throws BizException 20002 令牌过期（前端跳登录页）；20001 其余一切非法令牌
     */
    public LoginUser parse(String token) {
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        try {
            Long id = Long.valueOf(claims.getSubject());
            UserRole role = UserRole.valueOf(claims.get("role", String.class));
            String username = claims.get("username", String.class);
            return new LoginUser(id, username, role);
        } catch (RuntimeException e) {
            // 载荷被改坏或旧令牌缺字段：当成非法令牌，不放行半个身份
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    public long getExpireSeconds() {
        return expireSeconds;
    }
}
