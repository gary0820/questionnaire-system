package com.guizhou.survey.auth.support;

import com.guizhou.survey.common.auth.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** 名单/角色映射变化时推进学校汇总版本，不依赖定时任务或 TTL。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthHotDataVersion {

    private final StringRedisTemplate redis;

    public void bumpScopedSummary() {
        try {
            redis.opsForValue().increment(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION);
        } catch (Exception e) {
            log.warn("[热点数据版本] 学校汇总版本更新失败", e);
        }
    }
}
