package com.guizhou.survey.gateway;

import com.guizhou.survey.common.auth.JwtUtils;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.context.refresh.ContextRefresher;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 验证 Nacos 配置热更新的机制本身：{@code @RefreshScope} 的 bean 在 refresh 后被重建。
 *
 * <p>为什么用这种方法而不是真连 Nacos：这里要守的是"我们自己的装配对不对"——
 * 配置是否真的从 Nacos 拉下来、变化是否触发 refresh，已经由运行时的
 * {@code Refresh keys changed: [...]} 日志证明了；而"refresh 之后 JwtUtils 是否用上了新公钥"
 * 是代码问题，应该在单测里锁死，不能依赖某台机器上的 Nacos 内容。
 *
 * <p>用真实语义断言而不是比对字段：先用私钥 A 造一个 token，refresh 把公钥换成 B 之后，
 * 同一个 token 必须验签失败 —— 没有 {@code @RefreshScope} 时 JwtUtils 启动时就把公钥
 * 定成 final 字段，再怎么刷新都还是旧值，这个测试就是为了防止有人手滑删掉那个注解。
 */
@SpringBootTest(properties = {
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.config.enabled=false"
})
// 用 test profile 顶掉 application.yml 里的 dev：dev 那份会去 Nacos 拉配置，
// 而这里的 Nacos 是关掉的，导入又是非可选的，会直接启动失败
@ActiveProfiles("test")
class ConfigRefreshTest {

    /** 密钥对运行时生成（PEM 太长，不适合写死在注解里），通过 @DynamicPropertySource 注入 */
    static final KeyPair KEY_PAIR_A = generateRsaPair();
    static final KeyPair KEY_PAIR_B = generateRsaPair();
    static final String PUBLIC_KEY_A = toPemBase64(KEY_PAIR_A, "PUBLIC KEY");
    static final String PUBLIC_KEY_B = toPemBase64(KEY_PAIR_B, "PUBLIC KEY");

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) {
        // 正式配置在 Nacos 里，这里关掉 Nacos 就必须自己给 JwtUtils 一个公钥，
        // 否则 @ConditionalOnProperty(prefix="survey.jwt", name="public-key") 不成立
        registry.add("survey.jwt.public-key", () -> PUBLIC_KEY_A);
    }

    @Autowired
    private JwtUtils jwtUtils;
    @Autowired
    private ContextRefresher contextRefresher;
    @Autowired
    private ConfigurableEnvironment environment;

    @Test
    @DisplayName("★ refresh 换掉 survey.jwt.public-key 后，旧公钥验签的 token 立刻失效（无需重启）")
    void jwtUtilsRebuiltAfterRefresh() {
        String token = JwtUtils.issuer(toPemBase64(KEY_PAIR_A, "PRIVATE KEY"), 720)
                .generate(1L, "tester", "admin");
        // 初始公钥是 A：验签通过
        assertDoesNotThrow(() -> jwtUtils.parse(token));

        environment.getPropertySources().addFirst(
                new MapPropertySource("test-hot-reload", Map.of("survey.jwt.public-key", PUBLIC_KEY_B)));
        contextRefresher.refresh();

        // 关键：重新从容器里取，@RefreshScope 会给到重建后的实例；
        // 公钥已换成 B，私钥 A 签的 token 必须验签失败
        assertThrows(JwtException.class, () -> jwtUtils.parse(token));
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
