package com.guizhou.survey.common.feign;

import feign.Request;
import feign.RetryableException;
import feign.Retryer;

import java.util.concurrent.TimeUnit;

/**
 * Feign 重试策略：只对幂等的 GET 重试，写请求（POST/PUT/DELETE…）一次都不重试。
 *
 * <p>Spring Cloud OpenFeign 默认的 {@link Retryer.Default} 会对<b>所有</b>请求重试 5 次
 * （100ms 起步指数退避到 1s）。写操作在服务端可能已经生效、只是响应丢了，
 * 自动重试就是重复提交 —— 交卷这类接口重复写一次都是事故。所以默认策略必须换掉：
 * GET 失败大概率是瞬时网络抖动，重试到 3 次（1 原始 + 2 重试）是安全的；
 * 非 GET 立即抛错，交给 Sentinel fallbackFactory 降级或让上游决定。
 *
 * <p>本类有可变计数状态，注册成 bean 时必须 {@code @Scope(PROTOTYPE)}：
 * Feign 每个 client 一个子上下文，父上下文里的单例会被所有 client 共享，并发下计数互相污染。
 */
public class SurveyRetryer extends Retryer.Default {

    private static final int MAX_ATTEMPTS = 3;

    public SurveyRetryer() {
        super(100, TimeUnit.SECONDS.toMillis(1), MAX_ATTEMPTS);
    }

    @Override
    public void continueOrPropagate(RetryableException e) {
        if (e.request().httpMethod() != Request.HttpMethod.GET) {
            throw e;
        }
        super.continueOrPropagate(e);
    }

    /**
     * Feign 每次调用前都会 {@code retryer.clone()} 拿一个全新计数器；
     * 父类 clone 返回的是 {@link Retryer.Default}，不重写的话"只对 GET 重试"会被绕过。
     */
    @Override
    public Retryer clone() {
        return new SurveyRetryer();
    }
}
