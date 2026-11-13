package com.guizhou.survey.question;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireCreateRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireUpdateRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionnaireVO;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.component.QuestionRuleMaintenance;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.service.impl.QuestionnaireServiceImpl;
import com.guizhou.survey.question.support.QuestionnaireNameCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 问卷权限、批量契约、草稿和删除顺序。@author question @since 2026-10-31 */
@ExtendWith(MockitoExtension.class)
class QuestionnaireServiceImplTest {
    @Mock private QuestionnaireMapper mapper;
    @Mock private QuestionMapper questionMapper;
    @Mock private QuestionRuleMaintenance maintenance;
    @Mock private QuestionnaireLifecycle lifecycle;
    @Mock private QuestionnaireNameCache nameCache;
    private QuestionnaireServiceImpl service;

    @BeforeAll
    static void tables() {
        QuestionTestFixtures.initializeTables();
    }

    @BeforeEach
    void setUp() {
        service = new QuestionnaireServiceImpl(mapper, questionMapper, maintenance, lifecycle, nameCache);
    }

    @AfterEach
    void clearIdentity() {
        UserContext.clear();
    }

    @Test
    void internalBatchDoesNotRequireUserAndCleansNullsWithoutFilteringDrafts() {
        Questionnaire row = new Questionnaire();
        row.setId(1);
        row.setName("草稿");
        row.setStatus(0);
        row.setSortNo(10);
        QuestionnaireBriefDTO dto = new QuestionnaireBriefDTO();
        dto.setId(1);
        dto.setName("草稿");
        dto.setStatus(0);
        when(nameCache.names(List.of(1, 999))).thenReturn(List.of(dto));
        var result = service.names(Arrays.asList(1, null, 1, 999));
        assertEquals(1, result.size());
        assertEquals(0, result.getFirst().getStatus());
        verify(nameCache).names(List.of(1, 999));
        verifyNoInteractions(mapper);
    }

    @Test
    void emptyBatchesNeverGenerateUnboundedSql() {
        assertEquals(List.of(), service.names(null));
        assertEquals(List.of(), service.names(List.of()));
        assertEquals(List.of(), service.names(Arrays.asList(null, null)));
        verifyNoInteractions(mapper, nameCache);
    }

    @Test
    void delegatesLargeIdSetsToSharedNameCacheOnce() {
        List<Integer> ids = IntStream.rangeClosed(1, 1001).boxed().toList();
        when(nameCache.names(ids)).thenReturn(List.of());
        service.names(ids);
        verify(nameCache).names(ids);
        verifyNoInteractions(mapper);
    }

    @Test
    void rejectsUnauthenticatedAndExamineeBeforeReadingMapper() {
        assertEquals(ResultCode.UNAUTHORIZED.getCode(), assertThrows(BizException.class, service::list).getCode());
        UserContext.set(LoginUser.builder().role(Roles.EXAMINEE).build());
        assertEquals(ResultCode.FORBIDDEN.getCode(), assertThrows(BizException.class, service::list).getCode());
        verifyNoInteractions(mapper);
    }

    @Test
    void viewerCannotReadQuestionnaireListOrWrite() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).build());
        assertEquals(403, assertThrows(BizException.class, service::list).getCode());
        assertEquals(403, assertThrows(BizException.class, service::options).getCode());
        assertThrows(BizException.class, () -> service.delete(1));
        verifyNoInteractions(mapper, lifecycle, maintenance, questionMapper);
    }

    @Test
    void adminReceivesAllStatusesWithoutFilteringTheOrderedMapperResult() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        List<QuestionnaireVO> rows = List.of(
                QuestionnaireVO.builder().id(2).name("归档卷").status(2).sortNo(1).build(),
                QuestionnaireVO.builder().id(1).name("草稿卷").status(0).sortNo(2).build(),
                QuestionnaireVO.builder().id(3).name("已发布卷").status(1).sortNo(2).build());
        when(mapper.selectListWithCounts()).thenReturn(rows);
        assertSame(rows, service.list());
        verify(mapper).selectListWithCounts();
        verifyNoInteractions(lifecycle, maintenance, questionMapper);
    }

    @Test
    void adminReceivesEmptyArrayWhenNoQuestionnairesExist() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        when(mapper.selectListWithCounts()).thenReturn(List.of());
        assertEquals(List.of(), service.list());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            PermissionCodes.QUESTIONNAIRE_VIEW,
            PermissionCodes.QUESTION_VIEW,
            PermissionCodes.RULE_VIEW,
            PermissionCodes.ANSWER_ROLE_VIEW
    })
    void consumerPagesCanReadQuestionnaireOptions(String permission) {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).permissions(List.of(permission)).build());
        when(mapper.selectListWithCounts()).thenReturn(List.of(
                QuestionnaireVO.builder().id(3).name("已发布卷").status(1).sortNo(2).qnCount(8L).build()));

        var result = service.options();

        assertEquals(1, result.size());
        assertEquals(3, result.getFirst().getId());
        assertEquals(8L, result.getFirst().getQnCount());
    }

    @Test
    void createAlwaysPersistsDraftAndReturnsGeneratedId() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        QuestionnaireCreateRequestDTO request = new QuestionnaireCreateRequestDTO();
        request.setName(" 测试卷 ");
        request.setAllowMultiple(1);
        request.setSortNo(0);
        doAnswer(invocation -> {
            invocation.getArgument(0, Questionnaire.class).setId(15);
            return 1;
        }).when(mapper).insert(any(Questionnaire.class));
        assertEquals(15, service.create(request));
        ArgumentCaptor<Questionnaire> row = ArgumentCaptor.forClass(Questionnaire.class);
        verify(mapper).insert(row.capture());
        assertEquals(0, row.getValue().getStatus());
        assertEquals("测试卷", row.getValue().getName());
    }

    @Test
    void cannotPublishThroughOrdinaryUpdate() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        Questionnaire current = new Questionnaire();
        current.setStatus(0);
        when(lifecycle.lock(1)).thenReturn(current);
        QuestionnaireUpdateRequestDTO request = new QuestionnaireUpdateRequestDTO();
        request.setStatus(1);
        assertThrows(BizException.class, () -> service.update(1, request));
        verifyNoInteractions(mapper);
        verify(lifecycle, never()).notifyChanged(1);
    }

    @Test
    void deletesRulesBeforeQuestionsAndParent() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        Question question = new Question();
        question.setId(11);
        when(questionMapper.selectList(any())).thenReturn(List.of(question));
        service.delete(1);
        InOrder order = inOrder(lifecycle, maintenance, questionMapper, mapper);
        order.verify(lifecycle).lock(1);
        order.verify(questionMapper).selectList(any());
        order.verify(maintenance).deleteForQuestions(List.of(11));
        order.verify(questionMapper).delete(any());
        order.verify(mapper).deleteById(1);
        order.verify(lifecycle).notifyChanged(1);
    }
}
