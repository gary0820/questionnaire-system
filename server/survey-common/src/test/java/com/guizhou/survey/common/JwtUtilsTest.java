package com.guizhou.survey.common;

import com.guizhou.survey.common.auth.JwtUtils;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * RS256 签发/校验闭环 —— 模拟生产的密钥拓扑：auth 侧只有私钥，网关侧只有公钥。
 */
class JwtUtilsTest {

    private final KeyPair keyPair = generateRsaPair();
    private final JwtUtils issuer = JwtUtils.issuer(toPemBase64(keyPair, "PRIVATE KEY"), 720);
    private final JwtUtils verifier = JwtUtils.verifier(toPemBase64(keyPair, "PUBLIC KEY"));

    @Test
    @DisplayName("私钥签发 → 公钥验签通过，claims 完整还原")
    void signAndVerifyRoundTrip() {
        String token = issuer.generate(42L, "zhangsan", "admin");

        Claims claims = verifier.parse(token);

        assertEquals("42", claims.getSubject());
        assertEquals("zhangsan", claims.get("username", String.class));
        assertEquals("admin", claims.get("role", String.class));
    }

    @Test
    @DisplayName("★ 另一对密钥签的 token 验签失败（网关配错公钥时旧 token 全灭）")
    void tokenFromOtherKeyPairRejected() {
        JwtUtils otherIssuer = JwtUtils.issuer(toPemBase64(generateRsaPair(), "PRIVATE KEY"), 720);
        String token = otherIssuer.generate(1L, "a", "admin");

        assertThrows(JwtException.class, () -> verifier.parse(token));
    }

    @Test
    @DisplayName("过期 token 抛 ExpiredJwtException")
    void expiredTokenRejected() {
        JwtUtils shortLived = JwtUtils.issuer(toPemBase64(keyPair, "PRIVATE KEY"), 0);
        String token = shortLived.generate(1L, "a", "admin");

        assertThrows(ExpiredJwtException.class, () -> verifier.parse(token));
    }

    @Test
    @DisplayName("★ 校验端不能签发、签发端不能校验（角色搞反要响亮失败）")
    void roleMismatchFailsLoudly() {
        assertThrows(IllegalStateException.class, () -> verifier.generate(1L, "a", "admin"));
        assertThrows(IllegalStateException.class, () -> issuer.parse("any-token"));
    }

    @Test
    @DisplayName("非法密钥配置抛出带配置项名的异常")
    void garbageKeyConfigRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> JwtUtils.verifier(Base64.getEncoder()
                        .encodeToString("not-a-pem".getBytes(StandardCharsets.UTF_8))));
        assertTrue(e.getMessage().contains("survey.jwt.public-key"), e.getMessage());
    }

    private static KeyPair generateRsaPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** KeyPair → 配置文件里的形态：PEM 文本（64 列折行）再整体 base64 成单行。 */
    private static String toPemBase64(KeyPair keyPair, String keyType) {
        byte[] der = "PRIVATE KEY".equals(keyType)
                ? keyPair.getPrivate().getEncoded()
                : keyPair.getPublic().getEncoded();
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(der);
        String pem = "-----BEGIN " + keyType + "-----\n" + body + "\n-----END " + keyType + "-----";
        return Base64.getEncoder().encodeToString(pem.getBytes(StandardCharsets.UTF_8));
    }
}
