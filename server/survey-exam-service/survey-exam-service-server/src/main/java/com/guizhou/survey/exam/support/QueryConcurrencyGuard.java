package com.guizhou.survey.exam.support;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 管理端热点查询的进程内并发闸门。
 *
 * <p>最多 5 个实例，每实例限制同时在库内执行的重查询数，避免 7000 个学校账号同时刷新时
 * 把 Tomcat 虚拟线程全部压进 JDBC 连接池。等待超时返回 503，由前端提示稍后重试；
 * 不使用定时任务，也不需要额外的排队中间件。
 */
@Component
public class QueryConcurrencyGuard {

    private final Semaphore dashboard;
    private final Semaphore answer;
    private final long waitMillis;

    public QueryConcurrencyGuard(
            @Value("${survey.concurrency.dashboard-max-concurrent:48}") int dashboardPermits,
            @Value("${survey.concurrency.answer-max-concurrent:96}") int answerPermits,
            @Value("${survey.concurrency.wait-millis:3000}") long waitMillis) {
        this.dashboard = new Semaphore(Math.max(1, dashboardPermits), true);
        this.answer = new Semaphore(Math.max(1, answerPermits), true);
        this.waitMillis = Math.max(0L, waitMillis);
    }

    public <T> T dashboard(Supplier<T> action) {
        return execute(dashboard, action, "首页统计");
    }

    public <T> T answer(Supplier<T> action) {
        return execute(answer, action, "答卷查询");
    }

    private <T> T execute(Semaphore semaphore, Supplier<T> action, String scene) {
        boolean acquired = false;
        try {
            acquired = semaphore.tryAcquire(waitMillis, TimeUnit.MILLISECONDS);
            if (!acquired) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE,
                        scene + "访问人数较多，请稍后重试");
            }
            return action.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE,
                    scene + "请求等待被中断，请稍后重试");
        } finally {
            if (acquired) {
                semaphore.release();
            }
        }
    }
}
