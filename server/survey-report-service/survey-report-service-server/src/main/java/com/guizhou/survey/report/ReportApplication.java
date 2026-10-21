package com.guizhou.survey.report;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 统计报表服务。
 *
 * <p><b>不持有任何表</b>：看板、查询、导出全部通过其他服务的 /inner/** 聚合接口取数。
 * 聚合逻辑留在数据所属服务里，这里只负责拼装成前端要的形状 ——
 * 27 万份答卷的明细永远不跨服务搬运。
 *
 * <p>因为不连库，本模块的 pom 里没有 datasource / mybatis 相关依赖，
 * 也没有 application-dev.yml 的数据源配置。
 */
@SpringBootApplication
public class ReportApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReportApplication.class, args);
    }
}
