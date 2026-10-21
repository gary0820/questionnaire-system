package com.guizhou.survey.gateway;

import com.guizhou.survey.common.auth.JwtUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.context.refresh.ContextRefresher;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 验证 Nacos 配置热更新的机制本身：{@code @RefreshScope} 的 bean 在 refresh 后被重建。
 *
 * <p>为什么用这种方法而不是真连 Nacos：这里要守的是"我们自己的装配对不对"——
 * 配置是否真的从 Nacos 拉下来、变化是否触发 refresh，已经由运行时的
 * {@code Refresh keys changed: [...]} 日志证明了；而"refresh 之后 JwtUtils 是否用上了新值"
 * 是代码问题，应该在单测里锁死，不能依赖某台机器上的 Nacos 内容。
 *
 * <p>没有 {@code @RefreshScope} 时，JwtUtils 会在启动时把 {@code expire-minutes}
 * 算成 final 字段，之后再怎么刷新都还是旧值 —— 这个测试就是为了防止有人手滑删掉那个注解。
 */
@SpringBootTest(properties = {
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.config.enabled=false",
        // 正式配置在 Nacos 里，这里关掉 Nacos 就必须自己给 JwtUtils 一个密钥，
        // 否则 @ConditionalOnProperty(prefix="survey.jwt", name="secret") 不成立
        "survey.jwt.secret=test-secret-for-refresh-test-0123456789abcdef",
        "survey.jwt.expire-minutes=720"
})
// 用 test profile 顶掉 application.yml 里的 dev：dev 那份会去 Nacos 拉配置，
// 而这里的 Nacos 是关掉的，导入又是非可选的，会直接启动失败
@ActiveProfiles("test")
class ConfigRefreshTest {

    @Autowired
    private JwtUtils jwtUtils;
    @Autowired
    private ContextRefresher contextRefresher;
    @Autowired
    private ConfigurableEnvironment environment;

    @Test
    @DisplayName("★ 改 survey.jwt.expire-minutes 后 refresh，JwtUtils 用上新值（无需重启）")
    void jwtUtilsRebuiltAfterRefresh() {
        // 初始值来自上面的测试属性
        assertEquals(720 * 60_000L, jwtUtils.getExpireMillis());

        environment.getPropertySources().addFirst(
                new MapPropertySource("test-hot-reload", Map.of("survey.jwt.expire-minutes", "5")));
        contextRefresher.refresh();

        // 关键：重新从容器里取，@RefreshScope 会给到重建后的实例
        assertEquals(5 * 60_000L, jwtUtils.getExpireMillis());
    }
}
