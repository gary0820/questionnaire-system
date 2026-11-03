package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminAnswerServiceImplTest {
    @Mock private AnswerMapper mapper;
    @Mock private AuthUserClient auth;
    @Mock private QuestionClient questionClient;
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private ThreadPoolTaskExecutor indexExecutor;
    private AdminAnswerServiceImpl service;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), Answer.class);
    }

    @BeforeEach
    void setUp() {
        lenient().when(redis.opsForValue()).thenReturn(valueOperations);
        lenient().when(valueOperations.get(anyString())).thenReturn(null);
        service = new AdminAnswerServiceImpl(mapper,
                new AdminAnswerQuerySupport(
                        mapper, auth, questionClient, redis, new ObjectMapper(), indexExecutor),
                questionClient, new ObjectMapper(), redis);
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).build());
    }

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void enrichesUsersInOneBatchAndKeepsRowsWithMissingProfiles() {
        stubPage(List.of(answer(1, 10), answer(2, 10), answer(3, 20)), 3);
        when(auth.listByIds(List.of(10L, 20L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "account", "姓名", "学校", "市", "县"))));

        AnswerPageVO result = service.page(new AnswerPageRequestDTO());

        assertEquals(3, result.getTotal());
        assertEquals("account", result.getRows().get(0).getAccount());
        assertEquals("姓名", result.getRows().get(0).getName());
        assertEquals("学校", result.getRows().get(0).getSchoolName());
        assertEquals("市 / 县", result.getRows().get(0).getRegionName());
        assertNull(result.getRows().get(2).getName());
        assertNull(result.getRows().get(2).getRegionName());
        verify(auth).listByIds(List.of(10L, 20L));
    }

    @Test
    void combinesNameAndQuestionnaireFilters() {
        when(auth.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L, 20L)));
        stubPage(List.of(), 12);
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setRealName("  张  ");
        query.setQuestionnaireId(7);
        query.setPage(2);
        query.setSize(5);

        service.page(query);

        ArgumentCaptor<ExamUserIdQueryDTO> userQuery = ArgumentCaptor.forClass(ExamUserIdQueryDTO.class);
        verify(auth).listIdsByCondition(userQuery.capture());
        assertEquals("张", userQuery.getValue().getRealName());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Answer>> wrapper = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(wrapper.capture());
        String sql = wrapper.getValue().getSqlSegment();
        assertTrue(sql.contains("questionnaire_id ="));
        assertTrue(sql.contains("user_id IN"));
        assertTrue(sql.contains("LIMIT 5 OFFSET 5"));
        assertTrue(wrapper.getValue().getParamNameValuePairs().containsValue(7));
        assertTrue(wrapper.getValue().getParamNameValuePairs().values().containsAll(List.of(10L, 20L)));
    }

    @Test
    void noMatchingUsersReturnsEmptyWithoutQueryingAnswers() {
        when(auth.listIdsByCondition(any())).thenReturn(Result.ok(List.of()));
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setRealName("不存在");
        AnswerPageVO result = service.page(query);
        assertEquals(0, result.getTotal());
        assertTrue(result.getRows().isEmpty());
        verifyNoInteractions(mapper);
        verify(auth, never()).listByIds(anyList());
    }

    @Test
    void emptyPagePreservesTotalAndSkipsEnrichment() {
        stubPage(List.of(), 12);
        AnswerPageVO result = service.page(new AnswerPageRequestDTO());
        assertEquals(12, result.getTotal());
        assertTrue(result.getRows().isEmpty());
        verifyNoInteractions(auth);
    }

    @Test
    void deepPageReadsAscendingAndRestoresDescendingOrder() {
        stubPage(List.of(answer(1, 10), answer(2, 10)), 30);
        when(auth.listByIds(List.of(10L))).thenReturn(Result.ok(List.of()));
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setPage(3);
        query.setSize(10);

        AnswerPageVO result = service.page(query);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Answer>> wrapper =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper, times(2)).selectList(wrapper.capture());
        assertTrue(wrapper.getAllValues().get(0).getSqlSegment()
                .contains("ORDER BY create_time ASC,id ASC"));
        assertEquals(2L, result.getRows().getFirst().getId());
        assertEquals(1L, result.getRows().getLast().getId());
    }

    @Test
    void scheduledWarmupRefreshesAllAnswerTotal() {
        when(mapper.selectCount(any())).thenReturn(50_000_010L);

        service.refreshAnswerTotalCache();

        verify(mapper).selectCount(any());
        verify(valueOperations).set(eq("survey:exam:answer:total"), eq("50000010"), any());
    }

    @Test
    void rejectsNonAdminBeforeAccessingDependencies() {
        UserContext.set(LoginUser.builder().role("examinee").build());
        BizException error = assertThrows(BizException.class, () -> service.page(new AnswerPageRequestDTO()));
        assertEquals(ResultCode.FORBIDDEN.getCode(), error.getCode());
        verifyNoInteractions(mapper, auth);
    }

    @Test
    void unsubmittedPageIncludesQuestionnaireIdentity() {
        when(auth.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L, 20L)));
        Answer submitted = answer(1, 10);
        submitted.setQuestionnaireId(1);
        when(mapper.selectList(any())).thenReturn(List.of(submitted));
        QuestionnaireBriefDTO brief = new QuestionnaireBriefDTO();
        brief.setId(1);
        brief.setName("小学学生问卷");
        when(questionClient.names(List.of(1))).thenReturn(Result.ok(List.of(brief)));
        when(auth.listByIds(List.of(20L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(20L, "student20", "李静", "实验中学", "贵阳市", "云岩区"))));

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setRealName("张");
        UnsubmittedPageVO result = service.pageUnsubmitted(query);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRows().getFirst().getQuestionnaireId());
        assertEquals("小学学生问卷", result.getRows().getFirst().getQuestionnaireName());
        assertEquals("student20", result.getRows().getFirst().getAccount());
    }

    private void stubPage(List<Answer> records, long total) {
        when(mapper.selectCount(any())).thenReturn(total);
        if (total > 0) {
            when(mapper.selectList(any())).thenReturn(records, records);
        }
    }

    private static Answer answer(long id, long userId) {
        Answer answer = new Answer();
        answer.setId(id);
        answer.setUserId(userId);
        answer.setQuestionnaireId(7);
        return answer;
    }
}
