package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.QuestionnaireSelectionState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/** Non-expiring role lists protected by the shared catalogue/role transaction fence. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExamQuestionnaireSelectionCache {
    private static final TypeReference<List<ExamRoleQuestionnaireVO.Item>> ITEM_LIST = new TypeReference<>() { };
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public List<ExamRoleQuestionnaireVO.Item> get(Integer roleId) {
        if (roleId == null) return null;
        try {
            String json = state().get(roleId);
            return json == null ? null : objectMapper.readValue(json, ITEM_LIST);
        } catch (Exception e) {
            log.warn("[答卷角色问卷缓存] 读取失败，回源数据库 roleId={}", roleId, e);
            return null;
        }
    }

    public String version() {
        try {
            return state().version();
        } catch (RuntimeException e) {
            log.warn("[答卷角色问卷缓存] 状态不可用，回源数据库", e);
            return null;
        }
    }

    /** Compare the state before loading with the state at write time. */
    public boolean put(Integer roleId, List<ExamRoleQuestionnaireVO.Item> items, String version) {
        if (roleId == null || items == null || version == null) return false;
        try {
            return state().put(roleId, version, objectMapper.writeValueAsString(items));
        } catch (Exception e) {
            log.warn("[答卷角色问卷缓存] 回填失败 roleId={}", roleId, e);
            return false;
        }
    }

    /** Called after the role row has been locked, before its transaction commits. */
    public void evictAfterCommit(Integer roleId) {
        final String marker;
        try {
            marker = state().begin("role", roleId);
        } catch (RuntimeException e) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "问卷缓存暂不可用，请稍后重试");
        }
        Runnable finish = () -> finishChange(marker);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) { finish.run(); }
            });
        } else {
            finish.run();
        }
    }

    public void finishChange(String marker) {
        try {
            state().finish(marker);
        } catch (RuntimeException e) {
            log.warn("[答卷角色问卷缓存] 变更标记保留，等待同步恢复 marker={}", marker, e);
        }
    }

    public QuestionnaireSelectionState state() {
        return new QuestionnaireSelectionState(redis);
    }
}
