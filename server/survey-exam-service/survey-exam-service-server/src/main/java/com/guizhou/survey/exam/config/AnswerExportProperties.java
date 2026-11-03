package com.guizhou.survey.exam.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 异步导出配置。目录必须位于多个 exam 实例都能读写的共享存储。
 */
@Data
@Component
@ConfigurationProperties(prefix = "survey.export")
public class AnswerExportProperties {

    /** ZIP 最终文件目录；生产 Nacos 必须覆盖为共享目录。 */
    private String directory = System.getProperty("java.io.tmpdir") + "/survey-exports";

    /** 文件与任务状态保留分钟数。 */
    private long retentionMinutes = 24 * 60;

    /** 全服务同时生成任务上限。 */
    private int maxConcurrentJobs = 2;

    /** 工作线程心跳间隔秒数。 */
    private long heartbeatSeconds = 30;

    /** 心跳超过该秒数视为实例失联，可重新排队。 */
    private long staleSeconds = 120;
}
