package com.guizhou.survey.exam.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.question.api.client.QuestionClient;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerQuerySupportTest {
    @Mock private AnswerMapper answerMapper;
    @Mock private AuthUserClient authUserClient;
    @Mock private QuestionClient questionClient;
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private ThreadPoolTaskExecutor unsubmittedIndexExecutor;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "query-support-test"), Answer.class);
    }

    @Test
    void questionnaireIdsTakePrecedenceAndAreDistinctSorted() {
        AdminAnswerQuerySupport support = support();
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireId(9);
        query.setQuestionnaireIds(List.of(5, 1, 5));

        assertEquals(List.of(1, 5), support.questionnaireIds(query));

        query.setQuestionnaireIds(null);
        assertEquals(List.of(9), support.questionnaireIds(query));

        query.setQuestionnaireId(null);
        assertThrows(BizException.class, () -> support.questionnaireIds(query));
    }

    @Test
    void delegatesSchoolFilterToAuthAndBoundsCandidateCount() {
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L)));

        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setQuestionnaireId(1);
        query.setSchoolName("  guiyang  ");

        assertEquals(List.of(10L), support().matchedSubmittedUserIds(query));
        ArgumentCaptor<ExamUserIdQueryDTO> captor = ArgumentCaptor.forClass(ExamUserIdQueryDTO.class);
        org.mockito.Mockito.verify(authUserClient).listIdsByCondition(captor.capture());
        assertEquals("guiyang", captor.getValue().getSchoolName());
        assertEquals(1, captor.getValue().getQuestionnaireId());
        assertEquals(5001, captor.getValue().getLimit());
    }

    @Test
    void streamsUnsubmittedPageAndKeepsExactTotal() {
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L, 20L)));
        when(answerMapper.selectList(any())).thenReturn(List.of());
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setRealName("张");
        query.setPage(1);
        query.setSize(1);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(2, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 10L)), result.assignments());
        ArgumentCaptor<ExamUserIdQueryDTO> captor = ArgumentCaptor.forClass(ExamUserIdQueryDTO.class);
        org.mockito.Mockito.verify(authUserClient).listIdsByCondition(captor.capture());
        assertEquals(5001, captor.getValue().getLimit());
        assertEquals(0L, captor.getValue().getAfterId());
    }

    @Test
    void startsUnsubmittedIndexWithoutScanningUsersInRequestThread() {
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("survey:exam:{unsubmitted-1}:meta")).thenReturn(null);
        when(valueOperations.setIfAbsent(
                eq("survey:exam:{unsubmitted-1}:build-lock"), eq("1"), eq(Duration.ofMinutes(30))))
                .thenReturn(true);
        doNothing().when(unsubmittedIndexExecutor).execute(any(Runnable.class));
        AdminAnswerQuerySupport support = support();

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        AdminAnswerQuerySupport.UnsubmittedPageResult result = support.unsubmittedPage(query);

        assertTrue(result.indexing());
        assertEquals(0, result.total());
        verify(unsubmittedIndexExecutor).execute(any(Runnable.class));
        verify(authUserClient, never()).listIdsByCondition(any());
    }

    @Test
    void broadFilterStartsScopedIndexInsteadOfRejectingAtFiveThousand() {
        List<Long> candidateIds = LongStream.rangeClosed(1, 5001).boxed().toList();
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        when(valueOperations.setIfAbsent(anyString(), eq("1"), eq(Duration.ofMinutes(30))))
                .thenReturn(true);
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(candidateIds));
        doNothing().when(unsubmittedIndexExecutor).execute(any(Runnable.class));

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setSchoolName("实验");
        AdminAnswerQuerySupport.UnsubmittedPageResult result = support().unsubmittedPage(query);

        assertTrue(result.indexing());
        verify(answerMapper, never()).selectList(any());
    }

    @Test
    void staleAnswerVersionRejectsReadyIndexAndStartsRebuild() {
        when(redis.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("survey:exam:{unsubmitted-1}:meta")).thenReturn(
                "{\"status\":\"READY\",\"total\":10,\"chunks\":1,"
                        + "\"version\":\"v1\",\"answerVersion\":1,\"updatedAt\":1}");
        when(valueOperations.get("survey:exam:unsubmitted-version:1")).thenReturn("2");
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));

        AdminAnswerQuerySupport.UnsubmittedPageResult result = support().unsubmittedPage(query);

        assertTrue(result.indexing());
        verify(redis).delete("survey:exam:{unsubmitted-1}:meta");
    }

    @Test
    void streamingUnsubmittedDoesNotApplySubmittedPageLimit() {
        List<Long> candidateIds = LongStream.rangeClosed(1, 5001).boxed().toList();
        when(authUserClient.listIdsByCondition(any()))
                .thenReturn(Result.ok(candidateIds), Result.ok(List.of()));
        when(answerMapper.selectList(any())).thenReturn(List.of());
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setRealName("张");

        assertEquals(5001, collect(support(), query).size());
    }

    @Test
    void buildsAllUnsubmittedPersonQuestionnairePairsInStableOrder() {
        when(authUserClient.listIdsByCondition(questionnaireQuery(1))).thenReturn(Result.ok(List.of(10L, 20L)));
        when(authUserClient.listIdsByCondition(questionnaireQuery(5))).thenReturn(Result.ok(List.of(10L, 20L)));
        when(answerMapper.selectList(any())).thenReturn(
                List.of(answer(10L)), List.of(answer(20L)));

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(5, 1));
        List<UnsubmittedAssignment> assignments = collect(support(), query);

        assertEquals(List.of(
                new UnsubmittedAssignment(1, 20L),
                new UnsubmittedAssignment(5, 10L)
        ), assignments);
    }

    @Test
    void appliesSchoolFilterBeforeUnsubmittedPagination() {
        when(authUserClient.listIdsByCondition(ArgumentMatchers.argThat(
                item -> item != null && "实验".equals(item.getSchoolName()))))
                .thenReturn(Result.ok(List.of(20L)));
        when(answerMapper.selectList(any())).thenReturn(List.of());

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setSchoolName("实验");
        List<UnsubmittedAssignment> assignments = collect(support(), query);

        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), assignments);
    }

    private AdminAnswerQuerySupport support() {
        return new AdminAnswerQuerySupport(
                answerMapper, authUserClient, questionClient, redis, new ObjectMapper(),
                unsubmittedIndexExecutor);
    }

    private static ExamUserIdQueryDTO questionnaireQuery(int questionnaireId) {
        return ArgumentMatchers.argThat(query -> query != null
                && Integer.valueOf(questionnaireId).equals(query.getQuestionnaireId()));
    }

    private static List<UnsubmittedAssignment> collect(
            AdminAnswerQuerySupport support, UnsubmittedPageRequestDTO query) {
        List<UnsubmittedAssignment> assignments = new ArrayList<>();
        support.forEachUnsubmittedAssignment(query, assignments::add);
        return assignments;
    }

    private static Answer answer(long userId) {
        Answer answer = new Answer();
        answer.setUserId(userId);
        return answer;
    }
}
