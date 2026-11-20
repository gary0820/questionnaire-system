package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedCountVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AnswerDataScopeService;
import com.guizhou.survey.exam.support.ProfileAnswerCountService;
import com.guizhou.survey.exam.support.LatestAnswerCountService;
import com.guizhou.survey.exam.support.QueryConcurrencyGuard;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.SyncTaskExecutor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminAnswerServiceImplTest {
    @Mock private AnswerMapper mapper;
    @Mock private UnsubmittedAnswerMapper unsubmittedMapper;
    @Mock private AuthUserClient auth;
    @Mock private QuestionClient questionClient;
    @Mock private ProfileAnswerCountService profileAnswerCountService;
    @Mock private LatestAnswerCountService latestAnswerCountService;
    @Mock private AnswerDataScopeService answerDataScopeService;
    private AdminAnswerServiceImpl service;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), Answer.class);
    }

    @BeforeEach
    void setUp() {
        lenient().when(answerDataScopeService.scopedSchools()).thenReturn(null);
        service = new AdminAnswerServiceImpl(mapper,
                new AdminAnswerQuerySupport(
                        mapper, unsubmittedMapper, auth, questionClient,
                        answerDataScopeService, mock(ScopedSummaryCache.class),
                        new SyncTaskExecutor()),
                profileAnswerCountService, latestAnswerCountService,
                new QueryConcurrencyGuard(1, 1, 1000),
                questionClient, new ObjectMapper());
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void enrichesUsersInOneBatchAndKeepsRowsWithMissingProfiles() {
        stubGlobalPage(List.of(answer(1, 10), answer(2, 10), answer(3, 20)), 3);
        when(questionClient.names(List.of(7))).thenReturn(Result.ok(List.of()));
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
    void fillsQuestionnaireNameFromQuestionService() {
        stubGlobalPage(List.of(answer(1, 10)), 1);
        when(auth.listByIds(List.of(10L))).thenReturn(Result.ok(List.of()));
        QuestionnaireBriefDTO brief = new QuestionnaireBriefDTO();
        brief.setId(7);
        brief.setName("贵州省2025年义务教育质量监测教师问卷-体育教师（小学）");
        when(questionClient.names(List.of(7))).thenReturn(Result.ok(List.of(brief)));

        AnswerPageVO result = service.page(new AnswerPageRequestDTO());

        assertEquals("贵州省2025年义务教育质量监测教师问卷-体育教师（小学）",
                result.getRows().getFirst().getQuestionnaireName());
    }

    @Test
    void combinesNameAndQuestionnaireFilters() {
        when(profileAnswerCountService.count(null, 7, "张", null, null, null, null))
                .thenReturn(12L);
        when(mapper.selectLatestIdsByProfilePage(
                null, 7, "张", null, null, null, null, 5L, 5))
                .thenReturn(List.of());
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setRealName("  张  ");
        query.setQuestionnaireId(7);
        query.setPage(2);
        query.setSize(5);

        service.page(query);

        verify(profileAnswerCountService).count(null, 7, "张", null, null, null, null);
        verify(mapper).selectLatestIdsByProfilePage(
                null, 7, "张", null, null, null, null, 5L, 5);
        verify(auth, never()).listIdsByCondition(any());
    }

    @Test
    void noMatchingProfileReturnsEmptyWithoutFetchingUserIds() {
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setRealName("不存在");
        AnswerPageVO result = service.page(query);
        assertEquals(0, result.getTotal());
        assertTrue(result.getRows().isEmpty());
        verify(profileAnswerCountService).count(null, null, "不存在", null, null, null, null);
        verify(auth, never()).listIdsByCondition(any());
        verify(auth, never()).listByIds(anyList());
    }

    @Test
    void emptyPagePreservesTotalAndSkipsEnrichment() {
        stubGlobalPage(List.of(), 12);
        AnswerPageVO result = service.page(new AnswerPageRequestDTO());
        assertEquals(12, result.getTotal());
        assertTrue(result.getRows().isEmpty());
        verifyNoInteractions(auth);
    }

    @Test
    void knownTotalSkipsRepeatedCountOnPageChange() {
        when(mapper.selectLatestIdsPage(null, null, 10L, 10))
                .thenReturn(List.of(1L));
        when(mapper.selectList(any())).thenReturn(List.of(answer(1, 10)));
        when(questionClient.names(List.of(7))).thenReturn(Result.ok(List.of()));
        when(auth.listByIds(List.of(10L))).thenReturn(Result.ok(List.of()));
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setPage(2);
        query.setSize(10);
        query.setKnownTotal(20L);

        AnswerPageVO result = service.page(query);

        assertEquals(20L, result.getTotal());
        verifyNoInteractions(latestAnswerCountService);
    }

    @Test
    void deepPageAlsoReadsDescendingWithoutReversal() {
        when(latestAnswerCountService.count(null, null)).thenReturn(30L);
        when(mapper.selectLatestIdsPage(null, null, 20L, 10)).thenReturn(List.of(1L, 2L));
        when(mapper.selectList(any())).thenReturn(List.of(answer(1, 10), answer(2, 10)));
        when(questionClient.names(List.of(7))).thenReturn(Result.ok(List.of()));
        when(auth.listByIds(List.of(10L))).thenReturn(Result.ok(List.of()));
        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setPage(3);
        query.setSize(10);

        AnswerPageVO result = service.page(query);

        verify(mapper).selectLatestIdsPage(null, null, 20L, 10);
        assertEquals(1L, result.getRows().getFirst().getId());
        assertEquals(2L, result.getRows().getLast().getId());
    }

    @Test
    void rejectsNonAdminBeforeAccessingDependencies() {
        UserContext.set(LoginUser.builder().role("examinee").build());
        BizException error = assertThrows(BizException.class, () -> service.page(new AnswerPageRequestDTO()));
        assertEquals(ResultCode.FORBIDDEN.getCode(), error.getCode());
        verifyNoInteractions(mapper, auth);
    }

    @Test
    void schoolAdminUsesScopedCountAndSubmittedPage() {
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null, null, "S100"));
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(profileAnswerCountService.count(
                null, null, null, null, null, null, scopes)).thenReturn(1L);
        when(mapper.selectLatestIdsByProfilePage(
                null, null, null, null, null, null, scopes, 0L, 1))
                .thenReturn(List.of(1L));
        when(mapper.selectList(any())).thenReturn(List.of(answer(1, 10)));
        when(questionClient.names(List.of(7))).thenReturn(Result.ok(List.of()));
        when(auth.listByIds(List.of(10L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "student10", "张伟",
                        "六盘水市钟山区第80中学", "S100", "六盘水市", "钟山区"))));

        AnswerPageVO result = service.page(new AnswerPageRequestDTO());

        assertEquals(1, result.getTotal());
        assertEquals("六盘水市钟山区第80中学", result.getRows().getFirst().getSchoolName());
    }

    @Test
    void schoolAdminCannotOpenAnswerDetailOutsideScope() {
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null, null, "S100"));
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(mapper.selectById(1L)).thenReturn(answer(1, 10));
        when(auth.listByIds(List.of(10L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "student10", "张伟", "其他学校", "S-OTHER", "贵阳市", "云岩区"))));

        BizException error = assertThrows(BizException.class, () -> service.getDetail(1L));

        assertEquals(ResultCode.NOT_FOUND.getCode(), error.getCode());
        verifyNoInteractions(questionClient);
    }

    @Test
    void unsubmittedPageIncludesQuestionnaireIdentity() {
        when(unsubmittedMapper.selectRoleIds(1)).thenReturn(List.of(1));
        when(unsubmittedMapper.selectPageByRole(
                1, 1, null, "张", null, null, null, 0L, 11)).thenReturn(List.of(20L));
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

        assertNull(result.getTotal());
        assertFalse(result.isTotalKnown());
        assertFalse(result.isHasNext());
        assertEquals(1, result.getRows().getFirst().getQuestionnaireId());
        assertEquals("小学学生问卷", result.getRows().getFirst().getQuestionnaireName());
        assertEquals("student20", result.getRows().getFirst().getAccount());
    }

    @Test
    void schoolAdminUnsubmittedCountUsesSameSchoolScope() {
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null, null, "S100"));
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(unsubmittedMapper.selectRoleIds(5)).thenReturn(List.of(1));
        when(unsubmittedMapper.countCandidatesByRole(1, scopes)).thenReturn(10L);
        when(unsubmittedMapper.countAnsweredByRole(5, 1, scopes)).thenReturn(3L);
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(5));

        UnsubmittedCountVO result = service.countUnsubmitted(query);

        assertEquals(7L, result.getTotal());
        assertEquals(7L, result.getQuestionnaireCounts().getFirst().getTotal());
    }

    @Test
    void unsubmittedQueryRequiresDedicatedButtonPermission() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.ANSWER_VIEW)).build());

        BizException error = assertThrows(BizException.class,
                () -> service.countUnsubmitted(new UnsubmittedPageRequestDTO()));

        assertEquals(ResultCode.FORBIDDEN.getCode(), error.getCode());
        verifyNoInteractions(unsubmittedMapper);
    }

    private void stubGlobalPage(List<Answer> records, long total) {
        when(latestAnswerCountService.count(null, null)).thenReturn(total);
        if (total > 0) {
            when(mapper.selectLatestIdsPage(null, null, 0L, (int) Math.min(10L, total)))
                    .thenReturn(records.stream().map(Answer::getId).toList());
            if (!records.isEmpty()) {
                when(mapper.selectList(any())).thenReturn(records, records);
            }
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
