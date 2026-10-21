package com.guizhou.survey.common.feign;

import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FallbackFactory;

import java.lang.reflect.Proxy;

/**
 * Feign 降级工厂的通用基类。
 *
 * <p>用法：调用方的 Feign 接口写
 * {@code @FeignClient(name = "...", fallbackFactory = XxxClientFallbackFactory.class)}，
 * 再写一个
 * <pre>
 * &#64;Component
 * public class XxxClientFallbackFactory extends AbstractFallbackFactory&lt;XxxClient&gt; {
 *     public XxxClientFallbackFactory() {
 *         super(XxxClient.class);
 *     }
 * }
 * </pre>
 *
 * <p>为什么用 JDK 动态代理而不是让每个降级工厂手写实现类：
 * Feign 接口动辄十几个方法，手写等于把接口抄一遍，且每给接口加一个方法就要同步改实现类 ——
 * 漏一处就是降级时抛 {@code AbstractMethodError}，而那正是系统最脆弱的时刻。
 * 代理把"所有方法都返回同一个降级 Result"这件事一次做完。
 */
public abstract class AbstractFallbackFactory<T> implements FallbackFactory<T> {

    private final Class<T> type;

    protected AbstractFallbackFactory(Class<T> type) {
        this.type = type;
    }

    @Override
    @SuppressWarnings("unchecked")
    public T create(Throwable cause) {
        Result<Void> fallback = SentinelFallbacks.translate(cause);
        return (T) Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[]{type},
                (proxy, method, args) -> fallback);
    }
}
