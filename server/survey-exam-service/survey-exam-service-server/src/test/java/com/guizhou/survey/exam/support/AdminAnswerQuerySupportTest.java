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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
                1, 1, null, null, null, null, null, 0L, 3))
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
    void filteredAllQuestionnairePagesDoNotSkipLookaheadRows() {
        when(unsubmittedAnswerMapper.selectMappedQuestionnaireIds(null)).thenReturn(List.of(1, 2));
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectRoleIds(2)).thenReturn(List.of(2));
        when(unsubmittedAnswerMapper.selectPageByRole(
                anyInt(), anyInt(), isNull(), isNull(), eq("贵阳市"), isNull(), isNull(), anyLong(), anyInt()))
                .thenAnswer(invocation -> {
                    int questionnaireId = invocation.getArgument(0);
                    long offset = invocation.getArgument(7);
                    int limit = invocation.getArgument(8);
                    List<Long> users = questionnaireId == 1 ? List.of(10L, 11L, 12L)
                            : List.of(20L, 21L, 22L, 23L);
                    return users.stream().skip(offset).limit(limit).toList();
                });
        when(unsubmittedAnswerMapper.countByRole(1, 1, null, null, "贵阳市", null, null)).thenReturn(3L);
        when(unsubmittedAnswerMapper.countByRole(2, 2, null, null, "贵阳市", null, null)).thenReturn(4L);

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setCity("贵阳市");
        query.setSize(2);
        AdminAnswerQuerySupport support = support();

        query.setPage(1);
        AdminAnswerQuerySupport.UnsubmittedPageResult first = support.unsubmittedPage(query);
        query.setPage(2);
        AdminAnswerQuerySupport.UnsubmittedPageResult second = support.unsubmittedPage(query);
        query.setPage(3);
        AdminAnswerQuerySupport.UnsubmittedPageResult third = support.unsubmittedPage(query);
        query.setPage(4);
        AdminAnswerQuerySupport.UnsubmittedPageResult fourth = support.unsubmittedPage(query);

        assertEquals(List.of(new UnsubmittedAssignment(1, 10L), new UnsubmittedAssignment(1, 11L)),
                first.assignments());
        assertEquals(List.of(new UnsubmittedAssignment(1, 12L), new UnsubmittedAssignment(2, 20L)),
                second.assignments());
        assertEquals(List.of(new UnsubmittedAssignment(2, 21L), new UnsubmittedAssignment(2, 22L)),
                third.assignments());
        assertEquals(List.of(new UnsubmittedAssignment(2, 23L)), fourth.assignments());
        assertTrue(first.hasNext());
        assertTrue(second.hasNext());
        assertTrue(third.hasNext());
        assertFalse(fourth.hasNext());
    }

    @Test
    void deepAllQuestionnairePageClampsUsingRequestedPageSize() {
        when(unsubmittedAnswerMapper.selectMappedQuestionnaireIds(null)).thenReturn(List.of(1, 2));
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectRoleIds(2)).thenReturn(List.of(2));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, null)).thenReturn(12L);
        when(unsubmittedAnswerMapper.countCandidatesByRole(2, null)).thenReturn(13L);
        when(unsubmittedAnswerMapper.selectPageByRole(
                2, 2, null, null, null, null, null, 8L, 11))
                .thenReturn(List.of(208L, 209L, 210L, 211L, 212L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setPage(100_001);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result = support().unsubmittedPage(query);

        assertEquals(25L, result.total());
        assertTrue(result.totalKnown());
        assertFalse(result.hasNext());
        assertEquals(List.of(
                new UnsubmittedAssignment(2, 208L), new UnsubmittedAssignment(2, 209L),
                new UnsubmittedAssignment(2, 210L), new UnsubmittedAssignment(2, 211L),
                new UnsubmittedAssignment(2, 212L)), result.assignments());
    }

    @Test
    void countAllQuestionnairesSumsRealtimeQuestionnaireCounts() {
        when(unsubmittedAnswerMapper.selectMappedQuestionnaireIds(null)).thenReturn(List.of(1, 2));
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectRoleIds(2)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, null)).thenReturn(5L);
        when(unsubmittedAnswerMapper.countAnsweredByRole(1, 1, null)).thenReturn(3L);
        when(unsubmittedAnswerMapper.countAnsweredByRole(2, 1, null)).thenReturn(2L);

        AdminAnswerQuerySupport.UnsubmittedCountResult result =
                support().countUnsubmitted(new UnsubmittedPageRequestDTO());

        assertEquals(5L, result.total());
        assertEquals(List.of(
                new AdminAnswerQuerySupport.QuestionnaireCount(1, 2L),
                new AdminAnswerQuerySupport.QuestionnaireCount(2, 3L)), result.counts());
    }

    @Test
    void unsubmittedPageKeepsProfileFilterWithoutWaitingForTotal() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                eq(1), eq(1), isNull(), eq("张"), eq("贵阳市"), eq("云岩区"), eq("实验"),
                eq(0L), eq(11))).thenReturn(List.of(20L));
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

        assertNull(result.total());
        assertFalse(result.totalKnown());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
        verify(unsubmittedAnswerMapper, never()).countByRole(
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void pagePastEndReturnsEmptyPageWithoutCounting() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 20L, 11))
                .thenReturn(List.of());
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(3);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertNull(result.total());
        assertFalse(result.totalKnown());
        assertTrue(result.assignments().isEmpty());
        assertFalse(result.hasNext());
    }

    @Test
    void pageUsesOneExtraRowOnlyToSignalNextPage() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 0L, 2))
                .thenReturn(List.of(20L, 21L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(1);
        query.setSize(1);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertNull(result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
        assertTrue(result.hasNext());
    }

    @Test
    void deepPageUsesRequestedOffsetWithoutPrecounting() {
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, null, null, null, null, null, 50_000L, 11))
                .thenReturn(List.of(20L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(5_001);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertNull(result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
    }

    @Test
    void schoolScopeIsPassedIntoRealtimePageAndCountQueries() {
        SchoolScopeVO school = new SchoolScopeVO(100L, "六盘水市", "钟山区", "第80中学", null);
        List<SchoolScopeVO> scopes = List.of(school);
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(unsubmittedAnswerMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.selectPageByRole(
                1, 1, scopes, null, null, null, null, 0L, 11))
                .thenReturn(List.of(20L));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(1);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertNull(result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
    }

    private AdminAnswerQuerySupport support() {
        return new AdminAnswerQuerySupport(
                answerMapper, unsubmittedAnswerMapper, authUserClient, questionClient,
                answerDataScopeService, mock(ScopedSummaryCache.class),
                new SyncTaskExecutor());
    }
}
