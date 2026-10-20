package com.guizhou.survey.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与解析。
 *
 * 注意：JWT 的 payload 只是 base64 编码，不是加密 ——
 * 任何人拿到 token 都能解出里面的 userId / username。
 * 所以这里只放身份标识，绝不放密码、身份证号这类东西。
 */
@Component
public class JwtUtils {

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtils(@Value("${survey.jwt.secret}") String secret,
                    @Value("${survey.jwt.expire-minutes}") long expireMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireMinutes * 60_000L;
    }

    public String generate(Long userId, String username, String role) {
        long nowMillis = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .issuedAt(new Date(nowMillis))
                .expiration(new Date(nowMillis + expireMillis))
                .signWith(key)
                .compact();
    }

    /** 解析失败（过期 / 签名不对 / 格式错）会抛 JwtException，由调用方决定怎么处理。 */
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
    }

    public long getExpireMillis() {
        return expireMillis;
    }
}
