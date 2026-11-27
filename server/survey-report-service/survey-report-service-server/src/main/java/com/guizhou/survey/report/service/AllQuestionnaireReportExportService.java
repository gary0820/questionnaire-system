package com.guizhou.survey.report.service;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.util.CsvUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
public class AllQuestionnaireReportExportService {
    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(25);

    private final AuthOrgClient auth;
    private final ReportStatService reports;
    private final AsyncTaskExecutor executor;

    public AllQuestionnaireReportExportService(AuthOrgClient auth, ReportStatService reports,
            @Qualifier("reportExportExecutor") AsyncTaskExecutor executor) {
        this.auth = auth;
        this.reports = reports;
        this.executor = executor;
    }

    public byte[] export() {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        AdminPermissions.require(AdminPermissions.REPORT_EXPORT_ALL);
        LoginUser actor = UserContext.require();
        long deadline = System.nanoTime() + TIMEOUT_NANOS;

        Future<byte[]> task;
        try {
            task = executor.submit(() -> generateCsv(actor, deadline));
        } catch (RejectedExecutionException e) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "汇总导出繁忙，请稍后重试");
        }

        try {
            return task.get(Math.max(0L, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            task.cancel(true);
            throw exportTimeout();
        } catch (InterruptedException e) {
            task.cancel(true);
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "汇总导出已中断，请稍后重试");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof BizException businessError) {
                throw businessError;
            }
            log.warn("生成全部试卷辖区汇总失败", e.getCause());
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "汇总统计失败，请稍后重试");
        }
    }

    private byte[] generateCsv(LoginUser actor, long deadline) {
        UserContext.set(actor);
        try {
            checkDeadline(deadline);
            var questionnaires = auth.exportQuestionnaires().orThrow();
            StringBuilder csv = new StringBuilder(RegionSummaryCsv.ALL_HEADER);
            for (var questionnaire : questionnaires) {
                checkDeadline(deadline);
                for (var row : reports.region(questionnaire.getId(), false)) {
                    csv.append(CsvUtils.cell(questionnaire.getId())).append(',')
                            .append(CsvUtils.cell(questionnaire.getName())).append(',');
                    RegionSummaryCsv.appendRegion(csv, row, true);
                }
            }
            checkDeadline(deadline);
            if (csv.length() == RegionSummaryCsv.ALL_HEADER.length()) {
                throw new BizException("当前账号没有可导出的试卷汇总数据");
            }
            return csv.toString().getBytes(StandardCharsets.UTF_8);
        } finally {
            UserContext.clear();
        }
    }

    private void checkDeadline(long deadline) {
        if (Thread.currentThread().isInterrupted() || deadline - System.nanoTime() <= 0) {
            throw exportTimeout();
        }
    }

    private BizException exportTimeout() {
        return new BizException(ResultCode.SERVICE_UNAVAILABLE, "汇总导出超时，请稍后重试");
    }
}
