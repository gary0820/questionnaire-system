package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.api.dto.ExamRoleSaveDTO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.support.LoginSnapshotCache;
import com.guizhou.survey.auth.support.ExamQuestionnaireSelectionCache;
import com.guizhou.survey.auth.service.impl.ExamRoleServiceImpl;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 角色字典的编码唯一性、编码不可变与默认值。
 *
 * @author auth @since 2026-11-02
 */
@ExtendWith(MockitoExtension.class)
class ExamRoleServiceImplTest {

    @Mock
    private ExamRoleMapper examRoleMapper;
    @Mock
    private ExamRoleQuestionnaireMapper examRoleQuestionnaireMapper;
    @Mock
    private ExamUserMapper examUserMapper;
    @Mock
    private LoginSnapshotCache loginSnapshotCache;
    @Mock
    private ExamQuestionnaireSelectionCache questionnaireSelectionCache;

    @InjectMocks
    private ExamRoleServiceImpl service;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), ExamRole.class);
    }

    @BeforeEach
    void loginAsAdmin() {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    private static ExamRoleSaveDTO dto(String code, String name, Integer sortNo, Integer status) {
        ExamRoleSaveDTO dto = new ExamRoleSaveDTO();
        dto.setCode(code);
        dto.setName(name);
        dto.setSortNo(sortNo);
        dto.setStatus(status);
        return dto;
    }

    @Test
    void create_rejectsDuplicateCode() {
        // 库里没有 uk_code，不在这层挡会出现两个同 code 的角色，
        // 之后「按 code 找角色」拿到哪一条不确定，登录与年级校验都跟着错
        when(examRoleMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class,
                () -> service.create(dto("student_primary", "小学学生", 10, 1)));

        assertTrue(ex.getMessage().contains("角色编码已存在"));
        verify(examRoleMapper, never()).insert(any(ExamRole.class));
    }

    @Test
    void create_defaultsSortNoAndStatus() {
        // 不传 sortNo 排最前（0）、不传 status 默认启用：停用必须是显式动作
        when(examRoleMapper.selectCount(any())).thenReturn(0L);
        org.mockito.Mockito.doAnswer(invocation -> {
            invocation.<ExamRole>getArgument(0).setId(1);
            return 1;
        }).when(examRoleMapper).insert(any(ExamRole.class));

        service.create(dto("student_primary", "小学学生", null, null));

        ArgumentCaptor<ExamRole> captor = ArgumentCaptor.forClass(ExamRole.class);
        verify(examRoleMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getSortNo());
        assertEquals(1, captor.getValue().getStatus());
        // 编码前后空格要清掉，否则「student_primary 」与「student_primary」会当成两个角色
        assertEquals("student_primary", captor.getValue().getCode());
    }

    @Test
    void update_rejectsCodeChange() {
        // 学段判断完全依赖 code 的 _primary / _junior 后缀，改掉会让年级校验静默失效
        ExamRole exist = new ExamRole();
        exist.setId(1);
        exist.setCode("student_primary");
        when(examRoleMapper.selectForUpdate(1)).thenReturn(exist);

        BizException ex = assertThrows(BizException.class,
                () -> service.update(1, dto("student_junior", "小学学生", 10, 1)));

        assertTrue(ex.getMessage().contains("角色编码创建后不可修改"));
        verify(examRoleMapper, never()).updateById(any(ExamRole.class));
        verify(questionnaireSelectionCache, never()).evictAfterCommit(1);
    }

    @Test
    void update_rejectsMissingRole() {
        when(examRoleMapper.selectForUpdate(999)).thenReturn(null);

        BizException ex = assertThrows(BizException.class,
                () -> service.update(999, dto("whatever", "不存在的角色", 10, 1)));

        assertTrue(ex.getMessage().contains("角色不存在"));
    }

    @Test
    void update_invalidatesRoleQuestionnaireCacheAfterDatabaseWrite() {
        ExamRole exist = new ExamRole();
        exist.setId(1);
        exist.setCode("student_primary");
        when(examRoleMapper.selectForUpdate(1)).thenReturn(exist);

        service.update(1, dto("student_primary", "小学学生", 10, 1));

        verify(questionnaireSelectionCache).evictAfterCommit(1);
        verify(loginSnapshotCache).clear();
    }

    @Test
    void create_rejectsViewer() {
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.ADMIN).build());

        BizException ex = assertThrows(BizException.class,
                () -> service.create(dto("student_primary", "小学学生", 10, 1)));

        assertTrue(ex.getMessage().contains("未授权"));
        verify(examRoleMapper, never()).insert(any(ExamRole.class));
    }

    @Test
    void delete_rejectsRoleThatStillHasUsers() {
        ExamRole role = new ExamRole();
        role.setId(1);
        role.setName("小学教师");
        when(examRoleMapper.selectForUpdate(1)).thenReturn(role);
        when(examUserMapper.selectCount(any())).thenReturn(2L);

        BizException ex = assertThrows(BizException.class, () -> service.delete(1));

        assertTrue(ex.getMessage().contains("还有 2 名答卷者"));
        verify(examRoleQuestionnaireMapper, never()).delete(any());
        verify(examRoleMapper, never()).deleteById(1);
    }

    @Test
    void delete_removesRoleQuestionnaireAssignmentsAndRole() {
        ExamRole role = new ExamRole();
        role.setId(1);
        role.setName("小学教师");
        when(examRoleMapper.selectForUpdate(1)).thenReturn(role);
        when(examUserMapper.selectCount(any())).thenReturn(0L);

        service.delete(1);

        verify(examRoleQuestionnaireMapper).delete(any());
        verify(examRoleMapper).deleteById(1);
        verify(questionnaireSelectionCache).evictAfterCommit(1);
    }

    @Test
    void enabledOptionsExcludeDisabledRoles() {
        ExamRole enabled = new ExamRole();
        enabled.setId(1);
        enabled.setCode("student_primary");
        enabled.setName("小学学生");
        enabled.setSortNo(10);
        enabled.setStatus(1);
        ExamRole disabled = new ExamRole();
        disabled.setId(2);
        disabled.setCode("teacher_primary");
        disabled.setName("小学教师");
        disabled.setSortNo(20);
        disabled.setStatus(0);
        when(examRoleMapper.selectList(any())).thenReturn(List.of(enabled, disabled));

        var result = service.enabledOptions();

        assertEquals(List.of("小学学生"), result.stream().map(role -> role.getName()).toList());
    }
}
