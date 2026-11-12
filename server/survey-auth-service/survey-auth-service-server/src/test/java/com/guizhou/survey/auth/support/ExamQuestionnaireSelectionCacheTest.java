package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.RedisKeys;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/** 角色选卷缓存写后双删时序验证，不连接真实 Redis。 */
class ExamQuestionnaireSelectionCacheTest {

    @Test
    void evictDeletesImmediatelyAndAgainAfterDelay() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ExamQuestionnaireSelectionCache cache =
                new ExamQuestionnaireSelectionCache(redis, new ObjectMapper());

        cache.evictAfterCommit(4);

        verify(redis, timeout(1500).times(2)).delete(RedisKeys.roleQuestionnaires(4));
        cache.shutdown();
    }
}
