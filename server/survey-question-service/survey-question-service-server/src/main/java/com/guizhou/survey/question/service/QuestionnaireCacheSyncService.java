package com.guizhou.survey.question.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.common.auth.QuestionnaireSelectionState;
import com.guizhou.survey.common.auth.RedisKeyScanner;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.TreeSet;

/** Internal operations used by the administrator's cross-service sync job. */
@Service
@RequiredArgsConstructor
public class QuestionnaireCacheSyncService {
    private static final String PAPER_PREFIX = "survey:question:paper:";
    private final QuestionnaireMapper mapper;
    private final QuestionnaireSelectionCacheInvalidator invalidator;
    private final StringRedisTemplate redis;

    public void prepare() {
        redis.opsForValue().increment(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION);
        new QuestionnaireSelectionState(redis).invalidate();
        for (String key : RedisKeyScanner.scan(redis, "survey:question:names:*")) {
            redis.delete(key);
        }
    }

    public List<Integer> targets() {
        TreeSet<Integer> ids = new TreeSet<>();
        mapper.selectList(new LambdaQueryWrapper<Questionnaire>()
                .select(Questionnaire::getId).eq(Questionnaire::getStatus, 1))
                .forEach(q -> ids.add(q.getId()));
        for (String key : RedisKeyScanner.scan(redis, PAPER_PREFIX + "*")) {
            try {
                int id = Integer.parseInt(key.substring(PAPER_PREFIX.length()));
                if (id > 0) ids.add(id);
            } catch (NumberFormatException ignored) {
                // Other keys in the namespace are not paper IDs.
            }
        }
        return List.copyOf(ids);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recover(String marker) {
        String[] parts = marker == null ? new String[0] : marker.split(":", 4);
        if (parts.length != 4 || !"pending".equals(parts[0]) || !"question".equals(parts[1])) {
            throw new IllegalArgumentException("无效的问卷缓存标记");
        }
        Integer id = Integer.valueOf(parts[2]);
        mapper.selectForUpdate(id); // also waits for an in-flight delete to finish
        invalidator.finishChange(marker);
        if (new QuestionnaireSelectionState(redis).pending().contains(marker)) {
            throw new IllegalStateException("问卷缓存标记恢复失败");
        }
    }
}
