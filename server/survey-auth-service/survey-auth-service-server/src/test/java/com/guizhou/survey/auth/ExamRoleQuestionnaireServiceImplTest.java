package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.AuthHotDataVersion;
import com.guizhou.survey.auth.support.RegionCountCache;
import com.guizhou.survey.auth.support.ExamQuestionnaireSelectionCache;
import com.guizhou.survey.auth.service.impl.ExamRoleQuestionnaireServiceImpl;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 角色 × 问卷挂载：全量替换语义、去重、角色存在性与只读账号防护。
 *
 * @author auth @since 2026-11-02
 */
@ExtendWith(MockitoExtension.class)
class ExamRoleQuestionnaireServiceImplTest {

    @Mock
    private ExamRoleMapper examRoleMapper;
    @Mock
    private ExamRoleQuestionnaireMapper examRoleQuestionnaireMapper;
    @Mock
    private RegionCountCache regionCountCache;
    @Mock
    private ExamQuestionnaireSelectionCache questionnaireSelectionCache;
    @Mock
    private AuthHotDataVersion hotDataVersion;
    @Mock
    private AfterCommitExecutor afterCommitExecutor;

    @InjectMocks
    private ExamRoleQuestionnaireServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), ExamRoleQuestionnaire.class);
    }

    @BeforeEach
    void loginAsAdmin() {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    /** 角色 1 存在：三条会真正写库的用例各自声明，避免严格模式下出现未使用的 stub */
    private void roleExists() {
        ExamRole role = new ExamRole();
        role.setId(1);
        when(examRoleMapper.selectForUpdate(1)).thenReturn(role);
    }

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void save_dedupesRepeatedIds() {
        roleExists();
        // 重复映射会让 /inner/user/ids 把同一个人算两次（那边有 DISTINCT 兜底，但根上不该写脏数据）
        service.save(1, List.of(5, 5, 6, 6, 6));

        verify(examRoleQuestionnaireMapper, times(2)).insert(any(ExamRoleQuestionnaire.class));
    }

    @Test
    void save_clearsAllWhenEmpty() {
        roleExists();
        // 勾选框是完整快照：传空数组表示「一套都不挂」，不是「不改」
        service.save(1, List.of());

        verify(examRoleQuestionnaireMapper).delete(any());
        verify(examRoleQuestionnaireMapper, never()).insert(any(ExamRoleQuestionnaire.class));
        // 一套都不挂同样是「变更」：该角色的应签人数归零，缓存必须清
        verify(regionCountCache).evictAll();
        verify(questionnaireSelectionCache).evictAfterCommit(1);
    }

    @Test
    void save_replacesInsteadOfAppending() {
        roleExists();
        // 全量替换：先删干净再插，避免旧映射残留成"取消不掉的勾选"
        service.save(1, List.of(1, 2));

        verify(examRoleQuestionnaireMapper).delete(any());
        verify(examRoleQuestionnaireMapper, times(2)).insert(any(ExamRoleQuestionnaire.class));
        // 挂卷变了，这几套卷的应签人数跟着变 —— 必须立刻清缓存，不能等 5 分钟 TTL
        verify(regionCountCache).evictAll();
        verify(questionnaireSelectionCache).evictAfterCommit(1);
    }

    @Test
    void listByRoleCombinesRoleAndMappingsWithoutJoinQuery() {
        ExamRole role = new ExamRole();
        role.setId(1);
        role.setCode("student_primary");
        role.setName("小学学生");
        when(examRoleMapper.selectById(1)).thenReturn(role);
        ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
        mapping.setRoleId(1);
        mapping.setQuestionnaireId(9);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(mapping));

        List<ExamRoleQuestionnaireVO.Item> items = service.listByRole(1);

        assertEquals(1, items.size());
        assertEquals("student_primary", items.getFirst().getRoleCode());
        assertEquals("小学学生", items.getFirst().getRoleName());
        assertEquals(9, items.getFirst().getQuestionnaireId());
    }

    @Test
    void save_rejectsMissingRole() {
        // role_id 没有物理外键，写个不存在的角色也能插进去，之后永远查不出来
        BizException ex = assertThrows(BizException.class, () -> service.save(999, List.of(1)));

        assertTrue(ex.getMessage().contains("角色不存在"));
        verify(examRoleQuestionnaireMapper, never()).delete(any());
        verify(regionCountCache, never()).evictAll();
        verify(questionnaireSelectionCache, never()).evictAfterCommit(any());
    }

    @Test
    void save_rejectsViewer() {
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.ADMIN).build());

        BizException ex = assertThrows(BizException.class, () -> service.save(1, List.of(1)));

        assertTrue(ex.getMessage().contains("未授权"));
        verify(examRoleQuestionnaireMapper, never()).delete(any());
        verify(regionCountCache, never()).evictAll();
    }
}
