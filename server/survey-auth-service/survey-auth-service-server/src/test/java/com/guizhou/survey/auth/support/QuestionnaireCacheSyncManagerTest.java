package com.guizhou.survey.auth.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.QuestionnaireCacheSyncTaskVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.QuestionnaireSelectionState;
import com.guizhou.survey.question.api.client.QuestionClient;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionnaireCacheSyncManagerTest {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final ExamRoleMapper roles = mock(ExamRoleMapper.class);
    private final ExamUserService users = mock(ExamUserService.class);
    private final ExamQuestionnaireSelectionCache cache = mock(ExamQuestionnaireSelectionCache.class);
    private final QuestionnaireSelectionState state = mock(QuestionnaireSelectionState.class);
    private final QuestionClient question = mock(QuestionClient.class);
    private final QuestionnaireCacheSyncManager manager = new QuestionnaireCacheSyncManager(redis, new ObjectMapper(),
            roles, users, cache, question, mock(PlatformTransactionManager.class));

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), ExamRole.class);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() {
        when(redis.opsForValue()).thenReturn(values);
        when(redis.execute(any(RedisCallback.class))).thenReturn(Set.of());
        when(cache.state()).thenReturn(state);
        when(state.pending()).thenReturn(Set.of());
        when(state.version()).thenReturn("generation:1");
        when(question.prepareCacheSync()).thenReturn(Result.ok());
        when(question.cacheSyncTargets()).thenReturn(Result.ok(List.of(101, 102)));
        ExamRole role = new ExamRole();
        role.setId(4);
        when(roles.selectList(any())).thenReturn(List.of(role));
    }

    @AfterEach void shutdown() { manager.shutdown(); }

    private QuestionnaireCacheSyncTaskVO task() {
        var task = new QuestionnaireCacheSyncTaskVO();
        task.setTaskId("0123456789abcdef0123456789abcdef");
        return task;
    }

    @Test
    void refreshesBothKindsAndCountsOnlyCachedEntries() {
        when(question.refreshCache(101)).thenReturn(Result.ok(true));
        when(question.refreshCache(102)).thenReturn(Result.ok(false));
        when(users.syncRoleQuestionnaires(4)).thenReturn(true);
        var task = task();
        manager.run(task);
        assertEquals(LoginSyncTaskStatus.SUCCESS, task.getStatus());
        assertEquals(100, task.getProgress());
        assertEquals(2, task.getPaperProcessed());
        assertEquals(1, task.getPaperCached());
        assertEquals(1, task.getRoleCached());
    }

    @Test
    void downstreamFailureCannotBeReportedAsSuccess() {
        when(question.refreshCache(101)).thenReturn(Result.fail(ResultCode.SERVICE_UNAVAILABLE));
        var task = task();
        manager.run(task);
        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
        assertEquals(0, task.getPaperCached());
        verify(users, never()).syncRoleQuestionnaires(any());
    }

    @Test
    void concurrentCatalogueChangeFailsTheSync() {
        when(question.refreshCache(101)).thenReturn(Result.ok(true));
        when(question.refreshCache(102)).thenReturn(Result.ok(true));
        when(users.syncRoleQuestionnaires(4)).thenReturn(true);
        when(state.version()).thenReturn("generation:1", "generation:2");
        var task = task();
        manager.run(task);
        assertEquals(LoginSyncTaskStatus.FAILED, task.getStatus());
    }
}
