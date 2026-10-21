package com.guizhou.survey.gateway.sentinel;

import com.alibaba.csp.sentinel.adapter.gateway.sc.callback.GatewayCallbackManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Configuration;

/**
 * 把自定义的 {@link SentinelBlockHandler} 注册给 Sentinel。
 *
 * <p>为什么用 {@code SmartInitializingSingleton} 而不是 {@code @PostConstruct}：
 * SCA 的 {@code SentinelSCGAutoConfiguration} 也是在 {@code @PostConstruct} 里
 * 装默认处理器，两个 bean 的初始化顺序没有保证 —— 用 {@code @PostConstruct}
 * 有可能被它覆盖回去，表现是"限流生效了，但返回的是它默认的英文 JSON"。
 * {@code afterSingletonsInstantiated} 一定在全部单例初始化完之后执行，
 * 且早于 Netty 开始接收请求。
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class SentinelConfig implements SmartInitializingSingleton {

    private final SentinelBlockHandler blockHandler;

    @Override
    public void afterSingletonsInstantiated() {
        GatewayCallbackManager.setBlockHandler(blockHandler);
        log.info("[网关] Sentinel 限流/熔断处理器已注册");
    }
}
