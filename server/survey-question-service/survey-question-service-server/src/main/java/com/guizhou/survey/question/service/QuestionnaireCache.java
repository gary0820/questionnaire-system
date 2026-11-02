package com.guizhou.survey.question.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.domain.QuestionnaireStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/** 单版本 Redis 快照；所有变更提交前必须失效，缓存命中无需查库。@author question @since 2026-10-31 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireCache {
    private static final String KEY_PREFIX = "survey:question:paper:";
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final QuestionCacheProperties properties;

    /** Redis故障或损坏缓存时回源，但不吞掉数据库或业务校验错误。 */
    public QuestionnairePaperDTO get(Integer id) {
        try {
            String json = redis.opsForValue().get(KEY_PREFIX + id);
            if (json == null) {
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

    /** 调用方持有问卷锁，写入的是已经提交的完整定义。 */
    public void put(QuestionnairePaperDTO paper) {
        try {
            long jitter = ThreadLocalRandom.current().nextLong(properties.getTtlJitterSeconds() + 1);
            Duration ttl = Duration.ofSeconds(properties.getTtlSeconds() + jitter);
            redis.opsForValue().set(KEY_PREFIX + paper.getId(), objectMapper.writeValueAsString(paper), ttl);
        } catch (DataAccessException e) {
            log.warn("题库快照缓存写入失败，后续读取将回源。questionnaireId={}", paper.getId(), e);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("整卷快照序列化失败", e);
        }
    }

    /** 所有变更提交前禁止保留旧快照；失败必须回滚，不能仅记录日志后继续提交。 */
    public void evict(Integer id) {
        try {
            redis.delete(KEY_PREFIX + id);
        } catch (DataAccessException e) {
            log.warn("题库快照失效失败。questionnaireId={}", id, e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库缓存暂不可用，请稍后重试");
        }
    }
}
