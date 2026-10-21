package com.guizhou.survey.report;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 统计报表服务（阶段 4）。
 *
 * <p><b>不持有任何表</b>：看板、查询、导出、可视化全部通过 auth / question / exam
 * 三个服务的 /inner/** 聚合接口取数。聚合逻辑留在数据所属服务里，
 * 这里只负责拼装成前端要的形状 —— 27 万份答卷的明细永远不跨服务搬运。
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {
        "com.guizhou.survey.auth.client",
        "com.guizhou.survey.question.client",
        "com.guizhou.survey.exam.client"})
public class ReportApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReportApplication.class, args);
    }
}
