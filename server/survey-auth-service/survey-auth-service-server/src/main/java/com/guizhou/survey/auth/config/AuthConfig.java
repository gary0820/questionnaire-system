package com.guizhou.survey.auth.config;

import com.guizhou.survey.auth.support.ExamineePasswordEncoder;
import com.guizhou.survey.question.api.client.QuestionClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * auth 服务的局部配置。
 *
 * <p>{@code @EnableFeignClients} 只扫 question 一个 client 的包：
 * 选卷页要显示问卷中文名，调 question 的 {@code /inner/questionnaire/names}。
 * 不要写 {@code com.guizhou.survey} —— 那会把所有服务的 client 都装进来，
 * 某个 client 缺依赖时启动直接失败，而本服务根本用不到那些接口。
 *
 * <p>为什么 PasswordEncoder 自带：pom 引的是 {@code spring-security-crypto}
 * （只要加密算法，不要整套安全框架），Spring Boot 不会为它自动装配 Bean。
 * 这是刻意的 —— 引 {@code spring-boot-starter-security} 会给所有接口
 * 套一层默认登录拦截，还得写一堆配置去关掉。
 *
 * <p><b>为什么分成两档强度</b>：BCrypt 是纯 CPU 的，单次校验耗时直接决定登录吞吐。
 * 本机 12 核实测 cost=10 约 48ms（168 次/秒）、cost=8 约 12ms（680 次/秒）。
 * 考生端 27 万人集中登录，4 倍差距就是「27 分钟」和「6.6 分钟」的区别；
 * 管理端账号只有个位数，扛得住 cost=10，没必要一起降。
 *
 * <p>调低强度<b>不需要迁移数据</b>：BCrypt 密文自带 cost 字段，
 * {@code matches} 按密文里记录的 cost 计算，所以存量 cost=10 的老密码照样能验证通过，
 * 下次改密码时才写成新的 cost。
 */
@Configuration
@EnableFeignClients(basePackageClasses = QuestionClient.class)
public class AuthConfig {

    /** 管理员：账号少、权限大，保持默认强度（与 schema.sql 里 admin 那条 $2a$10$ 哈希一致） */
    private static final int ADMIN_BCRYPT_STRENGTH = 10;

    /**
     * 考生：27 万人集中登录，密码是学校统一发放的初始口令，强度换吞吐更划算。
     *
     * <p>不要为了"更安全"往上调到 12 —— 那会让每次登录多花约 3 倍 CPU，
     * 集中登录时直接把线程池压满。
     */
    private static final int EXAMINEE_BCRYPT_STRENGTH = 8;

    @Bean
    @Primary
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(ADMIN_BCRYPT_STRENGTH);
    }

    /**
     * 考生专用编码器。返回 {@link ExamineePasswordEncoder} 这个独立子类型而不是
     * 父类 {@code BCryptPasswordEncoder}：上面那条 Bean 的实例同样是 BCrypt，
     * 按父类类型注入会把两个候选都匹配上，{@code @Primary} 又把考生指回管理端那条，
     * 表现是「强度改了但哈希还是 cost 10」，且不报错。
     */
    @Bean
    public ExamineePasswordEncoder examineePasswordEncoder() {
        return new ExamineePasswordEncoder(EXAMINEE_BCRYPT_STRENGTH);
    }
}
