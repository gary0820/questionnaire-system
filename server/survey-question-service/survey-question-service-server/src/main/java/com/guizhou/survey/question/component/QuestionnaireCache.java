package com.guizhou.survey.question.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.domain.QuestionnaireStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** 单版本 Redis 快照；同 key 失效标记和条件回填阻止超时旧写复活，热命中无需查库。@author question @since 2026-10-31 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireCache {
    private static final String KEY_PREFIX = "survey:question:paper:";
    private static final String FENCE_PREFIX = "!question-cache-fence:";
    private static final DefaultRedisScript<Long> FILL_IF_CURRENT = new DefaultRedisScript<>();
    private static final DefaultRedisScript<Long> DELETE_IF_CURRENT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end",
            Long.class);

    static {
        FILL_IF_CURRENT.setLocation(new ClassPathResource("redis/questionnaire-paper-fill.lua"));
        FILL_IF_CURRENT.setResultType(Long.class);
    }

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /** Redis故障或损坏缓存时回源，但不吞掉数据库或业务校验错误。 */
    public QuestionnairePaperDTO get(Integer id) {
        try {
            String json = redis.opsForValue().get(KEY_PREFIX + id);
            if (json == null || json.startsWith(FENCE_PREFIX)) {
                return null;
            }
            QuestionnairePaperDTO paper = objectMapper.readValue(json, QuestionnairePaperDTO.class);
            // Redis 是外部输入；不让错卷、非发布态或残缺 JSON 绕过回源检查。
            if (paper == null || !id.equals(paper.getId())
                    || !QuestionnaireStatus.PUBLISHED.getCode().equals(paper.getStatus())
                    || paper.getName() == null || paper.getName().isBlank()
                    || paper.getAllowMultiple() == null || paper.getSortNo() == null
                    || paper.getQuestions() == null || paper.getQuestions().isEmpty() || paper.getRules() == null) {
                return null;
            }
            return paper;
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("题库快照读取失败，回源数据库。questionnaireId={}", id, e);
            return null;
        }
    }

    /** 锁内回源先取得独占令牌；Redis 不可用则只返回数据库结果，禁止无令牌回填。 */
    public String beginLoad(Integer id) {
        try {
            return replaceWithFence(id);
        } catch (DataAccessException e) {
            log.warn("题库回填令牌获取失败，本次仅回源不写缓存。questionnaireId={}", id, e);
            return null;
        }
    }

    /** 调用方持有问卷锁；Lua 原子比较令牌，失效或较新回填后拒绝执行旧 SET。 */
    public boolean put(QuestionnairePaperDTO paper, String fence) {
        if (fence == null) {
            return false;
        }
        try {
            return Long.valueOf(1).equals(redis.execute(FILL_IF_CURRENT, List.of(KEY_PREFIX + paper.getId()), fence,
                    objectMapper.writeValueAsString(paper)));
        } catch (DataAccessException e) {
            log.warn("题库快照缓存写入失败，后续读取将回源。questionnaireId={}", paper.getId(), e);
            return false;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("整卷快照序列化失败", e);
        }
    }

    /** 写入唯一失效标记，既移除可读快照也阻断旧回填；失败必须回滚，返回值可用于提交后刷新。 */
    public String evict(Integer id) {
        try {
            return replaceWithFence(id);
        } catch (DataAccessException e) {
            log.warn("题库快照失效失败。questionnaireId={}", id, e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库缓存暂不可用，请稍后重试");
        }
    }

    /** 单 key 命令：替换任意旧值并移除旧 TTL，不依赖 Redis 集群跨槽操作。 */
    private String replaceWithFence(Integer id) {
        String fence = FENCE_PREFIX + UUID.randomUUID();
        redis.opsForValue().set(KEY_PREFIX + id, fence);
        return fence;
    }

    /** 删除无效卷的标记时仍需比较令牌，不能删除并发产生的新快照。 */
    public boolean removeFence(Integer id, String fence) {
        return Long.valueOf(1).equals(redis.execute(DELETE_IF_CURRENT, List.of(KEY_PREFIX + id), fence));
    }
}
