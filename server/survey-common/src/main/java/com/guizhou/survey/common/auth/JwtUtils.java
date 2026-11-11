package com.guizhou.survey.common.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

/**
 * JWT 签发与解析（RS256 非对称密钥）。
 *
 * <p>由自动装配创建（见 {@code SurveyCoreAutoConfiguration}），不标 {@code @Component} ——
 * 否则每个服务都得自己扫包，网关又扫不到。
 *
 * <p>为什么用 RS256 而不是 HS256：对称密钥要求签发方（auth）和校验方（网关）持有同一个
 * secret，轮换时两边必须同时改、旧 token 全灭；非对称下 auth 独占私钥
 * （{@code survey.jwt.private-key}），网关只配公钥（{@code survey.jwt.public-key}），
 * 两边不再共享任何秘密。轮换 = auth 换新私钥 + 网关换对应新公钥。
 * （更平滑的 kid 多密钥过渡属于后续演进，当前一对密钥够用。）
 *
 * <p>配置值是 PEM 文本的 base64 单行：生产环境用 {@code JWT_PRIVATE_KEY} /
 * {@code JWT_PUBLIC_KEY} 环境变量传入时不必处理多行字符串。
 *
 * <p>注意：JWT 的 payload 只是 base64 编码，不是加密 ——
 * 任何人拿到 token 都能解出里面的 userId / username。
 * 所以这里只放身份标识，绝不放密码、身份证号这类东西。
 */
public class JwtUtils {

    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final long expireMillis;

    /**
     * 构造器保持 public：{@code @RefreshScope} 用 CGLIB 代理本类，private 构造器会代理失败。
     * 正常请用 {@link #issuer}/{@link #verifier} 工厂方法。
     */
    public JwtUtils(PrivateKey privateKey, PublicKey publicKey, long expireMinutes) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.expireMillis = expireMinutes * 60_000L;
    }

    /** 签发端：只有 auth 服务用。 */
    public static JwtUtils issuer(String privateKeyPemBase64, long expireMinutes) {
        return new JwtUtils(parsePrivateKey(privateKeyPemBase64), null, expireMinutes);
    }

    /** 校验端：只有网关用。 */
    public static JwtUtils verifier(String publicKeyPemBase64) {
        return new JwtUtils(null, parsePublicKey(publicKeyPemBase64), 0);
    }

    public String generate(Long userId, String username, String role) {
        if (privateKey == null) {
            throw new IllegalStateException("当前 JwtUtils 是校验端（只有公钥），不能签发 token");
        }
        long nowMillis = System.currentTimeMillis();
        return Jwts.builder()
                .id(java.util.UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .issuedAt(new Date(nowMillis))
                .expiration(new Date(nowMillis + expireMillis))
                .signWith(privateKey)
                .compact();
    }

    /** 解析失败（过期 / 签名不对 / 格式错）会抛 JwtException，由调用方决定怎么处理。 */
    public Claims parse(String token) {
        if (publicKey == null) {
            throw new IllegalStateException("当前 JwtUtils 是签发端（只有私钥），不能校验 token");
        }
        return Jwts.parser().verifyWith(publicKey).build()
                .parseSignedClaims(token).getPayload();
    }

    /** token 有效期（毫秒），签发端给 Redis 会话设 TTL 用。 */
    public long getExpireMillis() {
        return expireMillis;
    }

    private static PrivateKey parsePrivateKey(String pemBase64) {
        String derBase64 = pemBody(pemBase64, "PRIVATE KEY");
        try {
            return KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(derBase64)));
        } catch (Exception e) {
            throw new IllegalArgumentException("survey.jwt.private-key 不是合法的 RSA 私钥（需 PKCS#8 PEM 的 base64）", e);
        }
    }

    private static PublicKey parsePublicKey(String pemBase64) {
        String derBase64 = pemBody(pemBase64, "PUBLIC KEY");
        try {
            return KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(derBase64)));
        } catch (Exception e) {
            throw new IllegalArgumentException("survey.jwt.public-key 不是合法的 RSA 公钥（需 X.509 PEM 的 base64）", e);
        }
    }

    /** 配置值 → PEM 文本 → 去掉 BEGIN/END 头和所有空白，只剩 DER 的 base64。 */
    private static String pemBody(String pemBase64, String keyType) {
        String pem = new String(Base64.getMimeDecoder().decode(pemBase64), StandardCharsets.UTF_8);
        return pem.replace("-----BEGIN " + keyType + "-----", "")
                .replace("-----END " + keyType + "-----", "")
                .replaceAll("\\s", "");
    }
}
