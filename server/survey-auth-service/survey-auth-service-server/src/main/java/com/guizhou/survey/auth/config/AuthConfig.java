package com.guizhou.survey.auth.config;

import com.guizhou.survey.question.api.client.QuestionClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

/**
 * auth 服务的局部配置。
 *
 * <p>{@code @EnableFeignClients} 只扫 question 一个 client 的包：
 * 选卷页要显示问卷中文名，调 question 的 {@code /inner/questionnaire/names}。
 * 不要写 {@code com.guizhou.survey} —— 那会把所有服务的 client 都装进来，
 * 某个 client 缺依赖时启动直接失败，而本服务根本用不到那些接口。
 *
 * <p>密码采用明文存储策略，不再提供 BCrypt 编码器。
 * 历史 BCrypt 数据只在登录时做一次兼容校验，成功后回写明文。
 */
@Configuration
@EnableFeignClients(basePackageClasses = QuestionClient.class)
public class AuthConfig {
}
