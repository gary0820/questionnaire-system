package com.guizhou.survey.exam.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.question.api.client.QuestionClient;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.SyncTaskExecutor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class AdminAnswerQuerySupportTest {
    @Mock private AnswerMapper answerMapper;
    @Mock private UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    @Mock private AuthUserClient authUserClient;
    @Mock private QuestionClient questionClient;
    @Mock private AnswerDataScopeService answerDataScopeService;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "query-support-test"), Answer.class);
    }

    @BeforeEach
    void setUp() {
        lenient().when(answerDataScopeService.scopedSchools()).thenReturn(null);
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
        when(unsubmittedAnswerMapper.selectMappedQuestionnaireIds(null))
                .thenReturn(List.of(1, 2, 14));
        assertEquals(List.of(1, 2, 14), support.questionnaireIds(query));
    }

    @Test
    void detectsProfileFiltersForDirectDatabaseJoin() {
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setQuestionnaireId(1);
        query.setSchoolName("  guiyang  ");

        assertTrue(support().hasProfileFilter(query));
        query.setSchoolName(" ");
        assertFalse(support().hasProfileFilter(query));
    }

    @Test
    void firstAllQuestionnairePageReturnsRowsWithoutWaitingForTotal() {
        when(unsubmittedAnswerMapper.selectMappedQuestionnaireIds(null)).thenReturn(List.of(1, 2));
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 0L, 2))
                .thenReturn(List.of(10L, 11L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setPage(1);
        query.setSize(2);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertNull(result.total());
        assertFalse(result.totalKnown());
        assertEquals(List.of(
                new UnsubmittedAssignment(1, 10L),
                new UnsubmittedAssignment(1, 11L)), result.assignments());
        verify(unsubmittedAnswerMapper, never()).countCandidatesByRole(any(), any());
    }

    @Test
    void countAllQuestionnairesSumsRealtimeQuestionnaireCounts() {
        when(unsubmittedAnswerMapper.selectMappedQuestionnaireIds(null)).thenReturn(List.of(1, 2));
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectRoleIds(2)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countByRole(
                1, 1, null, null, null, null, null)).thenReturn(2L);
        when(unsubmittedAnswerMapper.countByRole(
                2, 1, null, null, null, null, null)).thenReturn(3L);

        AdminAnswerQuerySupport.UnsubmittedCountResult result =
                support().countUnsubmitted(new UnsubmittedPageRequestDTO());

        assertEquals(5L, result.total());
        assertEquals(List.of(
                new AdminAnswerQuerySupport.QuestionnaireCount(1, 2L),
                new AdminAnswerQuerySupport.QuestionnaireCount(2, 3L)), result.counts());
    }

    @Test
    void unsubmittedPageUsesRealtimeAntiJoinAndCurrentTotal() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                eq(1), eq(1), isNull(), eq("张"), eq("贵阳市"), eq("云岩区"), eq("实验"),
                eq(0L), eq(10))).thenReturn(List.of(20L));
        when(unsubmittedAnswerMapper.countByRole(
                eq(1), eq(1), isNull(), eq("张"), eq("贵阳市"), eq("云岩区"), eq("实验")))
                .thenReturn(2L);
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setRealName(" 张 ");
        query.setCity(" 贵阳市 ");
        query.setCounty(" 云岩区 ");
        query.setSchoolName(" 实验 ");
        query.setPage(1);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(2, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
        verify(authUserClient, never()).listIdsByCondition(any());
    }

    @Test
    void pagePastEndFallsBackToExactCountAndLastPage() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, null)).thenReturn(12L);
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 20L, 10))
                .thenReturn(List.of());
        when(unsubmittedAnswerMapper.countByRole(
                1, 1, null, null, null, null, null)).thenReturn(12L);
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 10L, 10))
                .thenReturn(List.of(20L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(3);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(12, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
    }

    @Test
    void largeSingleRoleCountUsesFourExactIdRanges() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, null)).thenReturn(40_000L);
        when(unsubmittedAnswerMapper.selectCandidateIdAtOffset(1, null, 10_000L))
                .thenReturn(100L);
        when(unsubmittedAnswerMapper.selectCandidateIdAtOffset(1, null, 20_000L))
                .thenReturn(200L);
        when(unsubmittedAnswerMapper.selectCandidateIdAtOffset(1, null, 30_000L))
                .thenReturn(300L);
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 0L, 10)).thenReturn(List.of(20L));
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 0L, 100L)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 100L, 200L)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 200L, 300L)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 300L, null)).thenReturn(2_500L);
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(1);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(10_000L, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
        verify(unsubmittedAnswerMapper, times(4))
                .countByRoleIdRange(
                        eq(1), eq(1), isNull(), isNull(), isNull(), isNull(), isNull(),
                        anyLong(), nullable(Long.class));
    }

    @Test
    void deepPageIsLocatedInsideOneExactIdPartition() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, null)).thenReturn(40_000L);
        when(unsubmittedAnswerMapper.selectCandidateIdAtOffset(1, null, 10_000L))
                .thenReturn(100L);
        when(unsubmittedAnswerMapper.selectCandidateIdAtOffset(1, null, 20_000L))
                .thenReturn(200L);
        when(unsubmittedAnswerMapper.selectCandidateIdAtOffset(1, null, 30_000L))
                .thenReturn(300L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 0L, 100L)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 100L, 200L)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 200L, 300L)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.countByRoleIdRange(
                1, 1, null, null, null, null, null, 300L, null)).thenReturn(2_500L);
        when(unsubmittedAnswerMapper.selectPageByRoleIdRange(
                1, 1, null, null, null, null, null, 300L, null, 2_490L, 10))
                .thenReturn(List.of(20L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(5_001);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(10_000L, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
        verify(unsubmittedAnswerMapper, never()).selectPageByRole(
                any(), any(), any(), any(), any(), any(), any(), anyLong(), anyInt());
    }

    @Test
    void schoolScopeIsPassedIntoRealtimePageAndCountQueries() {
        SchoolScopeVO school = new SchoolScopeVO(100L, "六盘水市", "钟山区", "第80中学", null);
        List<SchoolScopeVO> scopes = List.of(school);
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, scopes)).thenReturn(1L);
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, scopes, null, null, null, null, 0L, 10))
                .thenReturn(List.of(20L));
        when(unsubmittedAnswerMapper.countByRole(
                1, 1, scopes, null, null, null, null)).thenReturn(1L);
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(1);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(1L, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
    }

    private AdminAnswerQuerySupport support() {
        return new AdminAnswerQuerySupport(
                answerMapper, unsubmittedAnswerMapper, authUserClient, questionClient,
                answerDataScopeService,
                new SyncTaskExecutor());
    }
}
