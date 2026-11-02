package com.guizhou.survey.report;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 统计报表服务。
 *
 * <p><b>不持有任何表</b>：看板、查询、导出全部通过其他服务的 /inner/** 聚合接口取数。
 * 聚合逻辑留在数据所属服务里，这里只负责拼装成前端要的形状 ——
 * 27 万份答卷的明细永远不跨服务搬运。
 *
 * <p>因为不连库，本模块的 pom 里没有 datasource / mybatis 相关依赖，
 * 也没有 application-dev.yml 的数据源配置。
 *
 * <p><b>{@code @EnableFeignClients} 必须显式列出包名</b>：各服务的 client 模块
 * 在不同包里，不扫就报 "No qualifying bean of type XxxClient"。
 * <ul>
 *   <li>{@code auth} —— 拿按市州应签人数（{@code /inner/user/count-by-city}）</li>
 *   <li>{@code exam} —— <b>待加入</b>：等 exam 交付 {@code ExamReportClient} 后在这里补一行
 *       {@code "com.guizhou.survey.exam.api.client"}，并填
 *       {@code provider.impl.ExamAnswerProvider} 的 3 个方法体</li>
 * </ul>
 *
 * <p><b>不再依赖 question</b>：单题分析已确认不做，总览页只用计数、不需要题目与选项中文。
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {
        "com.guizhou.survey.auth.api.client"
})
public class ReportApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReportApplication.class, args);
    }
}
