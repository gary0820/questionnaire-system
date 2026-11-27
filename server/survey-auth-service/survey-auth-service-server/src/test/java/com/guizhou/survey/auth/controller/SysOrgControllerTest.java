package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.mapper.ScopedUserMapper;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.support.ScopeQuestionnaireCache;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 答卷管理获取问卷选项时的最小权限契约。 */
class SysOrgControllerTest {
    private OrgScopeService scope;
    private ScopedUserMapper scopedUsers;
    private QuestionClient questions;
    private ScopeQuestionnaireCache cache;
    private SysOrgController controller;

    @BeforeEach
    void setUp() {
        scope = mock(OrgScopeService.class);
        scopedUsers = mock(ScopedUserMapper.class);
        questions = mock(QuestionClient.class);
        cache = mock(ScopeQuestionnaireCache.class);
        controller = new SysOrgController(scope, scopedUsers, questions, cache);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void answerViewCanLoadScopedPublishedQuestionnaires() {
        LoginUser actor = LoginUser.builder()
                .role(Roles.ADMIN)
                .roleId(3L)
                .orgId(100L)
                .dataScope(DataScope.ORG_ONLY.getCode())
                .superAdmin(false)
                .permissions(List.of(PermissionCodes.ANSWER_VIEW))
                .build();
        UserContext.set(actor);
        when(cache.get(actor)).thenReturn(null);

        SchoolScopeVO school = new SchoolScopeVO(100L, "甲市", "甲县", "甲学校", null);
        when(scope.schoolsForScope()).thenReturn(List.of(school));
        when(scopedUsers.questionnaireIds(school)).thenReturn(List.of(11, 12));
        when(questions.names(List.of(11, 12))).thenReturn(Result.ok(List.of(
                questionnaire(11, "草稿问卷", 0),
                questionnaire(12, "已发布问卷", 1))));

        var result = controller.questionnaires();

        assertEquals(1, result.getData().size());
        assertEquals("已发布问卷", result.getData().get(0).getName());
    }

    @Test
    void answerViewCanLoadScopedOrgTree() {
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .dataScope(DataScope.ORG_AND_DESCENDANTS.getCode())
                .permissions(List.of(PermissionCodes.ANSWER_VIEW))
                .build());
        when(scope.tree()).thenReturn(List.of());

        assertEquals(List.of(), controller.tree().getData());
    }

    @Test
    void unrelatedPermissionCannotLoadQuestionnaires() {
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .dataScope(DataScope.ORG_ONLY.getCode())
                .permissions(List.of(PermissionCodes.USER_VIEW))
                .build());

        assertThrows(BizException.class, () -> controller.questionnaires());
    }

    @Test
    void exportQuestionnairesUsesTheSamePublishedListAcrossAuthorizedSchools() {
        LoginUser actor = LoginUser.builder()
                .role(Roles.ADMIN)
                .dataScope(DataScope.CUSTOM_ORG_SUBTREE.getCode())
                .permissions(List.of(PermissionCodes.REPORT_VIEW, PermissionCodes.REPORT_EXPORT_ALL))
                .build();
        UserContext.set(actor);
        when(cache.get(actor)).thenReturn(null);
        var first = new SchoolScopeVO(100L, "甲市", "甲县", "甲学校", null);
        var second = new SchoolScopeVO(101L, "乙市", "乙县", "乙学校", null);
        when(scope.schoolsForScope()).thenReturn(List.of(first, second));
        when(scopedUsers.questionnaireIds(first)).thenReturn(List.of(11, 12));
        when(scopedUsers.questionnaireIds(second)).thenReturn(List.of(12, 13));
        when(questions.names(List.of(11, 12, 13))).thenReturn(Result.ok(List.of(
                questionnaire(13, "已发布问卷B", 1),
                questionnaire(11, "草稿问卷", 0),
                questionnaire(12, "已发布问卷A", 1))));

        var rows = controller.exportQuestionnaires().orThrow();

        assertEquals(List.of(12, 13), rows.stream().map(row -> row.getId()).toList());
        assertEquals(controller.questionnaires().orThrow(), rows);
    }

    @Test
    void exportQuestionnairesRequiresReportViewAndExportPermissionsBeforeResolvingScope() {
        for (List<String> permissions : List.of(
                List.of(PermissionCodes.REPORT_VIEW, PermissionCodes.REPORT_EXPORT),
                List.of(PermissionCodes.REPORT_EXPORT_ALL))) {
            UserContext.set(LoginUser.builder().role(Roles.ADMIN).permissions(permissions).build());
            assertThrows(BizException.class, () -> controller.exportQuestionnaires());
        }
        verifyNoInteractions(scope, scopedUsers, questions, cache);
    }

    private QuestionnaireBriefDTO questionnaire(Integer id, String name, Integer status) {
        QuestionnaireBriefDTO item = new QuestionnaireBriefDTO();
        item.setId(id);
        item.setName(name);
        item.setStatus(status);
        item.setSortNo(0);
        return item;
    }
}
