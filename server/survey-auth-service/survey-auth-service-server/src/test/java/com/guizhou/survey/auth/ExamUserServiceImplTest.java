package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserImportRowDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.dto.SchoolIdImportRowRequestDTO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.RoleUserCountVO;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import com.guizhou.survey.auth.support.ExamQuestionnaireSelectionCache;
import com.guizhou.survey.auth.support.PasswordVerifier;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.support.RegionCountsCache;
import java.util.Map;
import java.util.Arrays;
import java.util.HashMap;
import com.guizhou.survey.auth.support.AuthHotDataVersion;
import com.guizhou.survey.auth.support.LoginSnapshotCache;
import com.guizhou.survey.auth.support.LoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.UserBriefCache;
import com.guizhou.survey.auth.support.RegionCountCache;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.service.impl.ExamUserServiceImpl;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import jakarta.validation.Validator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 答卷者名单的分页收口、重置密码与启停校验。
 *
 * @author auth @since 2026-11-02
 */
@ExtendWith(MockitoExtension.class)
class ExamUserServiceImplTest {

    @Mock
    private ExamUserMapper examUserMapper;
    @Mock
    private ExamRoleMapper examRoleMapper;
    @Mock
    private ExamRoleQuestionnaireMapper examRoleQuestionnaireMapper;
    @Mock
    private QuestionClient questionClient;
    @Mock
    private JwtUtils jwtUtils;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private PasswordVerifier passwordVerifier;
    @Mock
    private SessionRevoker sessionRevoker;
    @Mock
    private RegionCountCache regionCountCache;
    @Mock
    private AuthHotDataVersion hotDataVersion;
    @Mock
    private LoginSnapshotCache loginSnapshotCache;
    @Mock
    private LoginSnapshotSyncManager loginSnapshotSyncManager;
    @Mock
    private ExamQuestionnaireSelectionCache questionnaireSelectionCache;
    @Mock
    private UserBriefCache userBriefCache;
    @Mock
    private OrgScopeService orgScopeService;
    @Mock
    private Validator validator;
    @Mock
    private RegionCountsCache userRegionCountsCache;
    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private ExamUserServiceImpl service;

    /**
     * LambdaUpdateWrapper 要靠 TableInfo 里的列名缓存拼 SET 子句，
     * 不先注册就是 "Can not find table info"。拿 MP 自己的初始化方法注册一次即可，
     * 不需要真连库。
     */
    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), ExamUser.class);
    }

    /** 写方法要过 AdminOnly 那道闸，默认以 admin 登录 */
    @BeforeEach
    void loginAsAdmin() {
        UserContext.set(LoginUser.builder().userId(1L).username("admin").role(Roles.ADMIN)
                .dataScope(1).superAdmin(true)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        lenient().when(questionnaireSelectionCache.get(any())).thenReturn(null);
        lenient().when(questionnaireSelectionCache.version()).thenReturn("version:1");
    }

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void myQuestionnaires_onlyReturnsPublishedQuestionnaires() {
        UserContext.set(LoginUser.builder().userId(7L).role(Roles.EXAMINEE).build());
        ExamUser person = new ExamUser();
        person.setId(7L); person.setRoleId(1); person.setStatus(1);
        when(examUserMapper.selectById(7L)).thenReturn(person);
        ExamRole role = new ExamRole();
        role.setId(1); role.setCode("student_primary"); role.setName("小学学生"); role.setStatus(1);
        when(examRoleMapper.selectById(1)).thenReturn(role);
        ExamRoleQuestionnaire published = new ExamRoleQuestionnaire();
        published.setRoleId(1); published.setQuestionnaireId(1);
        ExamRoleQuestionnaire draft = new ExamRoleQuestionnaire();
        draft.setRoleId(1); draft.setQuestionnaireId(14);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(draft, published));
        when(questionClient.names(any())).thenReturn(Result.ok(List.of(
                brief(1, "小学学生问卷", 1, 10), brief(14, "草稿", 0, 99))));

        List<ExamRoleQuestionnaireVO.Item> rows = service.listMyQuestionnaires();

        assertEquals(1, rows.size());
        assertEquals(1, rows.get(0).getQuestionnaireId());
        assertEquals("小学学生问卷", rows.get(0).getQuestionnaireName());
        assertEquals(1, rows.get(0).getStatus());
        verify(questionnaireSelectionCache).put(eq(1), anyList(), eq("version:1"));
    }

    @Test
    void syncRoleReadsFreshPublishedMetadataAndRequiresSuccessfulCacheWrite() {
        when(examRoleMapper.selectById(1)).thenReturn(role(1, "student_primary", "小学学生"));
        ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
        mapping.setRoleId(1); mapping.setQuestionnaireId(11);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(mapping));
        when(questionClient.freshNames(List.of(11))).thenReturn(Result.ok(List.of(brief(11, "最新问卷", 1, 0))));
        when(questionnaireSelectionCache.put(eq(1), anyList(), eq("version:1"))).thenReturn(true, false);

        assertTrue(service.syncRoleQuestionnaires(1));
        assertThrows(BizException.class, () -> service.syncRoleQuestionnaires(1));
        verify(questionClient, never()).names(any());
    }

    @Test
    void myQuestionnaires_cacheHitSkipsRoleMappingAndQuestionService() {
        UserContext.set(LoginUser.builder().userId(7L).role(Roles.EXAMINEE).build());
        ExamUser person = new ExamUser();
        person.setId(7L);
        person.setRoleId(1);
        person.setStatus(1);
        when(examUserMapper.selectById(7L)).thenReturn(person);
        when(examRoleMapper.selectById(1)).thenReturn(role(1, "student_primary", "小学学生"));
        ExamRoleQuestionnaireVO.Item cached = new ExamRoleQuestionnaireVO.Item(
                1, 1, "student_primary", "小学学生", "小学学生问卷");
        when(questionnaireSelectionCache.get(1)).thenReturn(List.of(cached));

        List<ExamRoleQuestionnaireVO.Item> rows = service.listMyQuestionnaires();

        assertEquals(List.of(cached), rows);
        verify(examRoleQuestionnaireMapper, never()).selectList(any());
        verify(questionClient, never()).names(any());
    }

    @Test
    void myQuestionnaires_snapshotHitSkipsExamUserAndRoleQueries() {
        UserContext.set(LoginUser.builder().userId(7L).username("stu01").role(Roles.EXAMINEE).build());
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "$2a$08$hash", 1, 1, "student_primary", "小学学生",
                "张三", "测试小学", "三年级"));
        ExamRoleQuestionnaireVO.Item cached = new ExamRoleQuestionnaireVO.Item(
                1, 1, "student_primary", "小学学生", "小学学生问卷");
        when(questionnaireSelectionCache.get(1)).thenReturn(List.of(cached));

        List<ExamRoleQuestionnaireVO.Item> rows = service.listMyQuestionnaires();

        assertEquals(List.of(cached), rows);
        verify(examUserMapper, never()).selectById(anyLong());
        verify(examRoleMapper, never()).selectById(any());
    }

    @Test
    void selectQuestionnaire_snapshotHitSkipsExamUserAndRoleQueries() {
        UserContext.set(LoginUser.builder().userId(7L).username("stu01").role(Roles.EXAMINEE).build());
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "$2a$08$hash", 1, 1, "student_primary", "小学学生",
                "张三", "测试小学", "三年级"));
        ExamRoleQuestionnaireVO.Item cached = new ExamRoleQuestionnaireVO.Item(
                1, 1, "student_primary", "小学学生", "小学学生问卷");
        when(questionnaireSelectionCache.get(1)).thenReturn(List.of(cached));
        when(redis.opsForValue()).thenReturn(valueOperations);

        assertEquals(1, service.selectQuestionnaire("token", 1));

        verify(examUserMapper, never()).selectById(anyLong());
        verify(examRoleMapper, never()).selectById(any());
    }

    @Test
    void profile_snapshotHitSkipsExamUserAndRoleQueries() {
        UserContext.set(LoginUser.builder()
                .userId(7L).username("stu01").role(Roles.EXAMINEE).questionnaireId(1).build());
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "$2a$08$hash", 1, 1, "student_primary", "小学学生",
                "张三", "测试小学", "三年级"));
        when(questionnaireSelectionCache.get(1)).thenReturn(List.of(
                new ExamRoleQuestionnaireVO.Item(1, 1, "student_primary", "小学学生", "小学学生问卷"),
                new ExamRoleQuestionnaireVO.Item(1, 2, "student_primary", "小学学生", "小学体育问卷")));

        ExamProfileVO profile = service.profile();

        assertEquals(7L, profile.getUserId());
        assertEquals("张三", profile.getRealName());
        assertEquals("student_primary", profile.getRoleCode());
        assertEquals(1, profile.getQuestionnaireId());
        assertEquals("小学学生问卷", profile.getQuestionnaireName());

        when(redis.opsForValue()).thenReturn(valueOperations);
        assertEquals(2, service.selectQuestionnaire("token", 2));
        ExamProfileVO switchedProfile = service.profile();
        assertEquals(2, switchedProfile.getQuestionnaireId());
        assertEquals("小学体育问卷", switchedProfile.getQuestionnaireName());

        // 模拟刷新后由网关重新恢复会话。
        UserContext.set(LoginUser.builder()
                .userId(7L).username("stu01").role(Roles.EXAMINEE).questionnaireId(2).build());
        assertEquals("小学体育问卷", service.profile().getQuestionnaireName());

        verify(examUserMapper, never()).selectById(anyLong());
        verify(examRoleMapper, never()).selectById(any());
        verify(examRoleQuestionnaireMapper, never()).selectList(any());
        verify(questionClient, never()).names(any());
    }

    @Test
    void profile_cacheMissReloadsSelectedQuestionnaireName() {
        UserContext.set(LoginUser.builder()
                .userId(7L).username("stu01").role(Roles.EXAMINEE).questionnaireId(2).build());
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "$2a$08$hash", 1, 1, "student_primary", "小学学生",
                "张三", "测试小学", "三年级"));
        when(examRoleMapper.selectById(1)).thenReturn(role(1, "student_primary", "小学学生"));
        ExamRoleQuestionnaire first = new ExamRoleQuestionnaire();
        first.setRoleId(1); first.setQuestionnaireId(1);
        ExamRoleQuestionnaire second = new ExamRoleQuestionnaire();
        second.setRoleId(1); second.setQuestionnaireId(2);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(first, second));
        when(questionClient.names(List.of(1, 2))).thenReturn(Result.ok(List.of(
                brief(1, "小学学生问卷", 1, 10), brief(2, "小学体育问卷", 1, 20))));

        ExamProfileVO profile = service.profile();

        assertEquals(2, profile.getQuestionnaireId());
        assertEquals("小学体育问卷", profile.getQuestionnaireName());
        verify(questionnaireSelectionCache).put(eq(1), anyList(), eq("version:1"));
    }

    @Test
    void profile_unselectedOrUnavailableQuestionnaireHasNoName() {
        UserContext.set(LoginUser.builder().userId(7L).username("stu01").role(Roles.EXAMINEE).build());
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "$2a$08$hash", 1, 1, "student_primary", "小学学生",
                "张三", "测试小学", "三年级"));
        assertNull(service.profile().getQuestionnaireName());
        verify(questionnaireSelectionCache, never()).get(any());

        when(questionnaireSelectionCache.get(1)).thenReturn(List.of(
                new ExamRoleQuestionnaireVO.Item(1, 1, "student_primary", "小学学生", "小学学生问卷")));
        UserContext.set(LoginUser.builder()
                .userId(7L).username("stu01").role(Roles.EXAMINEE).questionnaireId(2).build());
        ExamProfileVO profile = service.profile();
        assertEquals(2, profile.getQuestionnaireId());
        assertNull(profile.getQuestionnaireName());
    }

    @Test
    void profile_remainsAvailableWhenQuestionnaireServiceFails() {
        UserContext.set(LoginUser.builder()
                .userId(7L).username("stu01").role(Roles.EXAMINEE).questionnaireId(1).build());
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "$2a$08$hash", 1, 1, "student_primary", "小学学生",
                "张三", "测试小学", "三年级"));
        when(examRoleMapper.selectById(1)).thenReturn(role(1, "student_primary", "小学学生"));
        ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
        mapping.setRoleId(1); mapping.setQuestionnaireId(1);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(mapping));
        when(questionClient.names(List.of(1))).thenThrow(new IllegalStateException("question unavailable"));

        ExamProfileVO profile = service.profile();

        assertEquals(7L, profile.getUserId());
        assertEquals(1, profile.getQuestionnaireId());
        assertNull(profile.getQuestionnaireName());
    }

    @Test
    void myQuestionnaires_failClosedWhenQuestionServiceUnavailable() {
        UserContext.set(LoginUser.builder().userId(7L).role(Roles.EXAMINEE).build());
        ExamUser person = new ExamUser();
        person.setId(7L); person.setRoleId(1); person.setStatus(1);
        when(examUserMapper.selectById(7L)).thenReturn(person);
        ExamRole role = new ExamRole();
        role.setId(1); role.setCode("student_primary"); role.setName("小学学生"); role.setStatus(1);
        when(examRoleMapper.selectById(1)).thenReturn(role);
        ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
        mapping.setRoleId(1); mapping.setQuestionnaireId(1);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(mapping));
        when(questionClient.names(any())).thenThrow(new IllegalStateException("question unavailable"));

        BizException ex = assertThrows(BizException.class, () -> service.listMyQuestionnaires());
        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), ex.getCode());
    }

    @Test
    void selectQuestionnaire_rejectsDraftEvenWhenRoleMappingExists() {
        UserContext.set(LoginUser.builder().userId(7L).role(Roles.EXAMINEE).build());
        ExamUser person = new ExamUser();
        person.setId(7L); person.setRoleId(1); person.setStatus(1);
        when(examUserMapper.selectById(7L)).thenReturn(person);
        ExamRole role = new ExamRole();
        role.setId(1); role.setCode("student_primary"); role.setName("小学学生"); role.setStatus(1);
        when(examRoleMapper.selectById(1)).thenReturn(role);
        ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
        mapping.setRoleId(1);
        mapping.setQuestionnaireId(14);
        when(examRoleQuestionnaireMapper.selectList(any())).thenReturn(List.of(mapping));
        when(questionClient.names(any())).thenReturn(Result.ok(List.of(
                brief(14, "草稿", 0, 99))));

        assertThrows(BizException.class, () -> service.selectQuestionnaire("token", 14));
        verify(redis, never()).opsForValue();
    }

    private QuestionnaireBriefDTO brief(Integer id, String name, Integer status, Integer sortNo) {
        QuestionnaireBriefDTO dto = new QuestionnaireBriefDTO();
        dto.setId(id); dto.setName(name); dto.setStatus(status); dto.setSortNo(sortNo);
        return dto;
    }

    private void loginAsSchoolAdmin(String permission) {
        UserContext.set(LoginUser.builder()
                .userId(2L)
                .username("school_admin")
                .role(Roles.ADMIN)
                .orgId(10L)
                .dataScope(3)
                .superAdmin(false)
                .permissions(List.of(permission))
                .build());
    }

    private SchoolScopeVO schoolScope() {
        return new SchoolScopeVO(10L, "贵阳市", "云岩区", "测试小学", null, null, "S10");
    }

    @Test
    void resetPassword_rejectsViewer() {
        // 只读账号不能改别人的密码：网关只校验"登录了没"，这道闸是唯一防线
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.ADMIN).build());

        BizException ex = assertThrows(BizException.class, () -> service.resetPassword(7L, "newpass123"));

        assertTrue(ex.getMessage().contains("未授权"));
        verify(examUserMapper, never()).update(any(), any());
    }

    @Test
    void page_capsOversizedPageSize() {
        // 前端传个 999999 就能把整张表拉进内存 —— size 必须被收口到 200
        ExamUserPageDTO dto = new ExamUserPageDTO();
        dto.setPage(1);
        dto.setSize(999_999);
        when(examUserMapper.countWithRole(any(), any())).thenReturn(1_000_000L);
        when(examUserMapper.selectPageIdsWithRole(any(), anyLong(), eq(200), anyBoolean(), any(), any()))
                .thenReturn(List.of());

        service.page(dto);

        verify(examUserMapper).selectPageIdsWithRole(
                any(), eq(0L), eq(200), eq(false), any(), any());
    }

    @Test
    void page_appliesSchoolScopeForSchoolAdmin() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ROSTER_VIEW);
        SchoolScopeVO scope = schoolScope();
        when(orgScopeService.schoolsForScope()).thenReturn(List.of(scope));
        when(examUserMapper.countWithRoleScoped(any(), any(), anyList())).thenReturn(0L);

        service.page(new ExamUserPageDTO());

        verify(examUserMapper).countWithRoleScoped(any(), any(),
                argThat(list -> list.size() == 1 && "测试小学".equals(list.get(0).getSchool())));
        verify(examUserMapper, never()).countWithRole(any(), any());
    }

    @Test
    void page_keepsAllScopeForNormalAdminThatIsNotSuperAdmin() {
        UserContext.set(LoginUser.builder()
                .userId(3L)
                .username("normal_admin")
                .role(Roles.ADMIN)
                .dataScope(1)
                .superAdmin(false)
                .permissions(List.of(com.guizhou.survey.common.auth.PermissionCodes.ROSTER_VIEW))
                .build());
        when(examUserMapper.countWithRole(any(), any())).thenReturn(0L);

        service.page(new ExamUserPageDTO());

        verify(examUserMapper).countWithRole(any(), any());
        verify(examUserMapper, never()).countWithRoleScoped(any(), any(), anyList());
        verify(orgScopeService, never()).schoolsForScope();
    }

    @Test
    void countByRole_usesScopedSchoolsForSchoolAdmin() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ANSWER_ROLE_VIEW);
        SchoolScopeVO scope = schoolScope();
        when(orgScopeService.schoolsForScope()).thenReturn(List.of(scope));
        when(examUserMapper.countByRole(anyList())).thenReturn(List.of(new RoleUserCountVO(1, 12L)));

        var result = service.countByRole();

        assertEquals(12L, result.getFirst().getUserCount());
        verify(examUserMapper).countByRole(
                argThat(list -> list.size() == 1 && "测试小学".equals(list.get(0).getSchool())));
    }

    @Test
    void countByRole_keepsAllScopeForNormalAdmin() {
        UserContext.set(LoginUser.builder()
                .userId(3L)
                .role(Roles.ADMIN)
                .dataScope(1)
                .permissions(List.of(com.guizhou.survey.common.auth.PermissionCodes.ANSWER_ROLE_VIEW))
                .build());
        when(examUserMapper.countByRole(isNull())).thenReturn(List.of());

        service.countByRole();

        verify(examUserMapper).countByRole(isNull());
        verify(orgScopeService, never()).schoolsForScope();
    }

    @Test
    void writeOperationsRejectOtherSchoolForSchoolAdmin() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ROSTER_RESET);
        when(orgScopeService.schoolsForScope()).thenReturn(List.of(schoolScope()));
        ExamUser other = new ExamUser();
        other.setId(9L);
        other.setCity("贵阳市");
        other.setCounty("南明区");
        other.setSchoolName("其他小学");
        other.setSchoolId("S-OTHER");
        when(examUserMapper.selectById(9L)).thenReturn(other);

        assertThrows(BizException.class, () -> service.resetPassword(9L, "newpass123"));
        verify(examUserMapper, never()).update(any(), any());
    }

    @Test
    void globalSnapshotSyncRejectsSchoolAdmin() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ROSTER_SYNC);

        assertThrows(BizException.class, () -> service.startLoginSnapshotSync());
        verify(examUserMapper, never()).selectList(any());
        verify(loginSnapshotSyncManager, never()).start();
    }

    @Test
    void importCannotTakeOverAccountFromAnotherSchool() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ROSTER_IMPORT);
        when(orgScopeService.schoolsForScope()).thenReturn(List.of(schoolScope()));
        ExamRole role = role(3, "teacher_primary");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        ExamUser existing = new ExamUser();
        existing.setId(9L);
        existing.setUsername("existing");
        existing.setCity("贵阳市");
        existing.setCounty("南明区");
        existing.setSchoolName("其他小学");
        existing.setSchoolId("S-OTHER");
        when(examUserMapper.selectList(any())).thenReturn(List.of(existing));
        ExamUserImportRowDTO row = new ExamUserImportRowDTO();
        row.setLineNo(2);
        row.setUsername("existing");
        row.setRoleCode("teacher_primary");
        row.setCity("贵阳市");
        row.setCounty("云岩区");
        row.setSchoolName("测试小学");
        row.setSchoolId("S10");
        when(validator.validate(row)).thenReturn(Set.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(1, result.getFailed());
        assertTrue(result.getErrors().get(0).getReason().contains("不属于授权学校"));
        verify(examUserMapper, never()).updateById(any(ExamUser.class));
    }

    @Test
    void schoolIdBackfillUpdatesOnlyMatchingAccountsAndReportsConflicts() {
        SchoolIdImportRowRequestDTO first = new SchoolIdImportRowRequestDTO();
        first.setLineNo(2); first.setUsername("principal"); first.setSchoolId("00123");
        SchoolIdImportRowRequestDTO conflict = new SchoolIdImportRowRequestDTO();
        conflict.setLineNo(3); conflict.setUsername("principal"); conflict.setSchoolId("00999");
        SchoolIdImportRowRequestDTO missing = new SchoolIdImportRowRequestDTO();
        missing.setLineNo(4); missing.setUsername("missing"); missing.setSchoolId("00123");
        when(validator.validate(any(SchoolIdImportRowRequestDTO.class))).thenReturn(Set.of());
        ExamUser existing = new ExamUser();
        existing.setId(9L); existing.setUsername("principal");
        existing.setCity("贵阳市"); existing.setCounty("云岩区"); existing.setSchoolName("测试小学"); existing.setSchoolId("S10");
        when(examUserMapper.selectList(any())).thenReturn(List.of(existing));
        when(examUserMapper.update(isNull(), any())).thenReturn(1);

        var result = service.importSchoolIds(List.of(first, conflict, missing));

        assertEquals(1, result.getUpdated());
        assertEquals(2, result.getFailed());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ExamUser>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(examUserMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getSqlSet().contains("school_id"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("00123"));
        assertTrue(captor.getValue().getSqlSegment().contains("CAST(city AS BINARY)"));
        assertTrue(!captor.getValue().getSqlSet().contains("password"));
    }

    @Test
    void schoolIdBackfillUsesExistingIdentityWhenTargetIdAlreadyExists() {
        SchoolIdImportRowRequestDTO row = new SchoolIdImportRowRequestDTO();
        row.setLineNo(2);
        row.setUsername("principal");
        row.setSchoolId("3738");
        when(validator.validate(any(SchoolIdImportRowRequestDTO.class))).thenReturn(Set.of());
        ExamUser existing = new ExamUser();
        existing.setId(9L);
        existing.setUsername("principal");
        existing.setCity("贵阳市");
        existing.setCounty("云岩区");
        existing.setSchoolName("测试小学");
        existing.setSchoolId("S10");
        when(examUserMapper.selectList(any())).thenReturn(List.of(existing));
        ExamineeOrgRow target = new ExamineeOrgRow();
        target.setSchoolId("3738");
        target.setCity("安顺市");
        target.setCounty("关岭县");
        target.setSchoolName("尧上小学");
        when(examUserMapper.listSchoolIdentities(any())).thenReturn(List.of(target));
        when(examUserMapper.update(isNull(), any())).thenReturn(1);

        var result = service.importSchoolIds(List.of(row));

        assertEquals(1, result.getUpdated());
        assertEquals(0, result.getFailed());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ExamUser>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(examUserMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getSqlSet().contains("school_name"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("尧上小学"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("安顺市"));
    }

    @Test
    void schoolIdBackfillRejectsAccountsOutsideSchoolScope() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ROSTER_IMPORT);
        when(orgScopeService.schoolsForScope()).thenReturn(List.of(schoolScope()));
        SchoolIdImportRowRequestDTO row = new SchoolIdImportRowRequestDTO();
        row.setLineNo(2); row.setUsername("other"); row.setSchoolId("00123");
        when(validator.validate(row)).thenReturn(Set.of());
        ExamUser user = new ExamUser();
        user.setId(10L); user.setUsername("other"); user.setCity("贵阳市");
        user.setCounty("南明区"); user.setSchoolName("其他小学"); user.setSchoolId("S-OTHER");
        when(examUserMapper.selectList(any())).thenReturn(List.of(user));

        assertEquals(1, service.importSchoolIds(List.of(row)).getFailed());
        verify(examUserMapper, never()).update(any(), any());
    }

    @Test
    void schoolIdJsonPresenceDistinguishesOldClientsFromExplicitClear() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        ExamUserSaveDTO omitted = mapper.readValue("{}", ExamUserSaveDTO.class);
        ExamUserSaveDTO cleared = mapper.readValue("{\"schoolId\":null}", ExamUserSaveDTO.class);
        assertTrue(!omitted.isSchoolIdPresent());
        assertTrue(cleared.isSchoolIdPresent());
    }

    @Test
    void changingSchoolWithoutNewCodeClearsThePreviousCode() {
        ExamUser existing = examUser(7L, "学生");
        existing.setRoleId(2); existing.setSchoolId("00123");
        when(examUserMapper.selectById(7L)).thenReturn(existing);
        when(examRoleMapper.selectById(2)).thenReturn(role(2, "teacher_primary"));
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        ExamUserSaveDTO dto = studentDto(null);
        dto.setSchoolName("另一所学校");

        service.update(7L, dto);

        assertNull(existing.getSchoolId());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ExamUser>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(examUserMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getSqlSet().contains("school_id"));
    }

    @Test
    void oldEditRequestWithoutSchoolIdPreservesCodeWhenSchoolIsUnchanged() {
        ExamUser existing = examUser(7L, "学生");
        existing.setRoleId(2); existing.setSchoolId("00123");
        when(examUserMapper.selectById(7L)).thenReturn(existing);
        when(examRoleMapper.selectById(2)).thenReturn(role(2, "teacher_primary"));
        when(examUserMapper.update(isNull(), any())).thenReturn(1);

        service.update(7L, studentDto(null));

        assertEquals("00123", existing.getSchoolId());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ExamUser>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(examUserMapper).update(isNull(), captor.capture());
        assertTrue(!captor.getValue().getSqlSet().contains("school_id"));
    }

    @Test
    void schoolIdReadRequiresExportPermissionAndEnforcesSchoolScope() {
        loginAsSchoolAdmin(com.guizhou.survey.common.auth.PermissionCodes.ANSWER_EXPORT);
        when(orgScopeService.schoolsForScope()).thenReturn(List.of(schoolScope()));
        ExamUser user = new ExamUser();
        user.setId(9L); user.setCity("贵阳市"); user.setCounty("南明区");
        user.setSchoolName("其他小学"); user.setSchoolId("00123");
        when(examUserMapper.selectList(any())).thenReturn(List.of(user));
        assertThrows(BizException.class, () -> service.schoolIds(List.of(9L)));

        UserContext.set(LoginUser.builder().role(Roles.ADMIN).superAdmin(true).permissions(List.of()).build());
        assertThrows(BizException.class, () -> service.schoolIds(List.of(9L)));
    }

    @Test
    void importWritesNewAccountsWithOneBatchUpsert() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenReturn(1);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());
        ExamUserImportRowDTO row = importRow("new_user", "teacher_primary");
        when(validator.validate(row)).thenReturn(Set.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(1, result.getImported());
        assertEquals(0, result.getUpdated());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("new_user", captor.getValue().getFirst().getUsername());
        assertEquals("123456", captor.getValue().getFirst().getPassword());
        assertEquals(1, captor.getValue().getFirst().getStatus());
        verify(examUserMapper, never()).insert(any(ExamUser.class));
    }

    @Test
    void importRemovesLineBreaksFromSchoolIdentityFields() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenReturn(1);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());
        ExamUserImportRowDTO row = importRow(" new\n_user ", "teacher_primary");
        row.setSchoolName("关岭布依族苗族自治县\n永宁镇尧上小学");
        row.setCity("安顺\t市");
        row.setCounty("关岭\n县");
        row.setSchoolId("37\t38");
        when(validator.validate(any(ExamUserImportRowDTO.class))).thenReturn(Set.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(1, result.getImported());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        ExamUser imported = captor.getValue().getFirst();
        assertEquals("new_user", imported.getUsername());
        assertEquals("关岭布依族苗族自治县永宁镇尧上小学", imported.getSchoolName());
        assertEquals("安顺市", imported.getCity());
        assertEquals("关岭县", imported.getCounty());
        assertEquals("3738", imported.getSchoolId());
    }

    @Test
    void importWashesDifferentSchoolNamesForSameSchoolIdInOneBatch() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenReturn(2);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());
        ExamUserImportRowDTO first = importRow("first", "teacher_primary");
        first.setLineNo(2);
        ExamUserImportRowDTO second = importRow("second", "teacher_primary");
        second.setLineNo(3);
        second.setSchoolName("另一所学校");
        when(validator.validate(any(ExamUserImportRowDTO.class))).thenReturn(Set.of());

        var result = service.importUsers(List.of(first, second), false);

        assertEquals(2, result.getImported());
        assertEquals(0, result.getFailed());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        assertTrue(captor.getValue().stream()
                .allMatch(user -> "测试小学".equals(user.getSchoolName())));
    }

    @Test
    void importWashesLineBreaksForSameSchoolIdInOneBatch() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenReturn(2);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());
        ExamUserImportRowDTO first = importRow("first", "teacher_primary");
        first.setSchoolName("关岭县\n永宁镇小学");
        ExamUserImportRowDTO second = importRow("second", "teacher_primary");
        second.setSchoolName("关岭县永宁镇小学");
        when(validator.validate(any(ExamUserImportRowDTO.class))).thenReturn(Set.of());

        var result = service.importUsers(List.of(first, second), false);

        assertEquals(2, result.getImported());
        assertEquals(0, result.getFailed());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        assertTrue(captor.getValue().stream()
                .allMatch(user -> "关岭县永宁镇小学".equals(user.getSchoolName())));
    }

    @Test
    void importTreatsFullWidthPunctuationAsSameSchoolIdentityAndUsesOneText() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenReturn(2);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());
        ExamUserImportRowDTO first = importRow("first", "teacher_primary");
        first.setSchoolName("测试学校（小学）");
        ExamUserImportRowDTO second = importRow("second", "teacher_primary");
        second.setSchoolName("测试学校(小学)");
        when(validator.validate(any(ExamUserImportRowDTO.class))).thenReturn(Set.of());

        var result = service.importUsers(List.of(first, second), false);

        assertEquals(2, result.getImported());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        assertTrue(captor.getValue().stream()
                .allMatch(user -> "测试学校（小学）".equals(user.getSchoolName())));
    }

    @Test
    void importUsesExistingDatabaseIdentityForSchoolId() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        ExamineeOrgRow existing = new ExamineeOrgRow();
        existing.setSchoolId("S10");
        existing.setCity("安顺市");
        existing.setCounty("关岭县");
        existing.setSchoolName("数据库中已有学校");
        when(examUserMapper.listSchoolIdentities(any())).thenReturn(List.of(existing));
        ExamUserImportRowDTO row = importRow("conflict_user", "teacher_primary");
        when(validator.validate(row)).thenReturn(Set.of());
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenReturn(1);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(1, result.getImported());
        assertEquals(0, result.getFailed());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        ExamUser imported = captor.getValue().getFirst();
        assertEquals("数据库中已有学校", imported.getSchoolName());
        assertEquals("安顺市", imported.getCity());
        assertEquals("关岭县", imported.getCounty());
    }

    @Test
    void importBatchUpsertKeepsExistingPasswordAndStatusOutOfTheUpdate() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        ExamUser existing = new ExamUser();
        existing.setId(9L);
        existing.setUsername("existing");
        existing.setPassword("keep-password");
        existing.setStatus(0);
        existing.setCity("贵阳市");
        existing.setCounty("云岩区");
        existing.setSchoolName("测试小学");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of(existing));
        when(examUserMapper.batchUpsert(anyList())).thenReturn(1);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of(existing));
        ExamUserImportRowDTO row = importRow("existing", "teacher_primary");
        when(validator.validate(row)).thenReturn(Set.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(0, result.getImported());
        assertEquals(1, result.getUpdated());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ExamUser>> captor = ArgumentCaptor.forClass(List.class);
        verify(examUserMapper).batchUpsert(captor.capture());
        ExamUser update = captor.getValue().getFirst();
        assertEquals(9L, update.getId());
        assertEquals("existing", update.getUsername());
        assertNull(update.getPassword());
        assertEquals(0, update.getStatus());
    }

    @Test
    void importFallsBackToPerRowInsertWhenBatchWriteFails() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenThrow(new RuntimeException("batch failed"));
        when(examUserMapper.insert(any(ExamUser.class))).thenReturn(1);
        when(examUserMapper.selectBatchIds(anyList())).thenReturn(List.of());
        ExamUserImportRowDTO row = importRow("fallback_user", "teacher_primary");
        when(validator.validate(row)).thenReturn(Set.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(1, result.getImported());
        verify(examUserMapper).insert(any(ExamUser.class));
    }

    @Test
    void importRowFailure_doesNotExposeDatabaseException() {
        ExamRole role = role(3, "teacher_primary", "小学教师");
        when(examRoleMapper.selectList(any())).thenReturn(List.of(role));
        when(examUserMapper.selectList(any())).thenReturn(List.of());
        when(examUserMapper.batchUpsert(anyList())).thenThrow(new RuntimeException("batch failed"));
        when(examUserMapper.insert(any(ExamUser.class))).thenThrow(new RuntimeException("SQL: insert secret"));
        ExamUserImportRowDTO row = importRow("failed_user", "teacher_primary");
        when(validator.validate(row)).thenReturn(Set.of());

        var result = service.importUsers(List.of(row), false);

        assertEquals(1, result.getFailed());
        assertEquals("写入失败，请检查数据后重试", result.getErrors().getFirst().getReason());
    }

    @Test
    void page_usesDefaultSizeWhenNull() {
        ExamUserPageDTO dto = new ExamUserPageDTO();
        dto.setSize(null);
        when(examUserMapper.countWithRole(any(), any())).thenReturn(1_000_000L);
        when(examUserMapper.selectPageIdsWithRole(any(), anyLong(), eq(20), anyBoolean(), any(), any()))
                .thenReturn(List.of());

        service.page(dto);

        verify(examUserMapper).selectPageIdsWithRole(
                any(), eq(0L), eq(20), eq(false), any(), any());
    }

    @Test
    void page_skipsListQueryWhenTotalIsZero() {
        // 总数为 0 还去查列表等于白跑一次注定空的全表扫描
        ExamUserPageDTO dto = new ExamUserPageDTO();
        when(examUserMapper.countWithRole(any(), any())).thenReturn(0L);

        assertEquals(0L, service.page(dto).getTotal());

        verify(examUserMapper, never())
                .selectPageIdsWithRole(any(), anyLong(), any(Integer.class),
                        anyBoolean(), any(), any());
    }

    @Test
    void pageAlwaysUsesDatabaseTotalWhenNoFilters() {
        when(examUserMapper.countWithRole(any(), any())).thenReturn(10_000_019L);
        when(examUserMapper.selectPageIdsWithRole(any(), eq(0L), eq(20), eq(false), any(), any()))
                .thenReturn(List.of());

        ExamUserPageDTO dto = new ExamUserPageDTO();
        ExamUserPageVO result = service.page(dto);

        assertEquals(10_000_019L, result.getTotal());
        verify(examUserMapper).countWithRole(any(), any());
    }

    @Test
    void page_usesReverseOrderForDeepPages() {
        ExamUserPageDTO dto = new ExamUserPageDTO();
        dto.setPage(3);
        dto.setSize(10);
        when(examUserMapper.countWithRole(any(), any())).thenReturn(30L);
        when(examUserMapper.selectPageIdsWithRole(any(), eq(0L), eq(10), eq(true), any(), any()))
                .thenReturn(List.of());

        service.page(dto);

        verify(examUserMapper).selectPageIdsWithRole(
                any(), eq(0L), eq(10), eq(true), any(), any());
    }

    @Test
    void page_narrowsUsernamePrefixToUniqueIndexRange() {
        ExamUserPageDTO dto = new ExamUserPageDTO();
        dto.setUsername("user01");
        when(examUserMapper.countWithRole(any(), any())).thenReturn(1L);
        when(examUserMapper.selectPageIdsWithRole(any(), eq(0L), eq(1), eq(false), any(), any()))
                .thenReturn(List.of());

        service.page(dto);

        ArgumentCaptor<String> upper = ArgumentCaptor.forClass(String.class);
        verify(examUserMapper).countWithRole(eq(dto), upper.capture());
        assertEquals("user02", upper.getValue());
        verify(examUserMapper).selectPageIdsWithRole(
                eq(dto), eq(0L), eq(1), eq(false), eq("user02"), any());
    }

    @Test
    void listIds_rejectsOversizedLimit() {
        // 内部接口也必须收口，不能让调用方一次拉回整张千万级名单。
        ExamUserIdQueryDTO dto = new ExamUserIdQueryDTO();
        dto.setRealName("孙");
        dto.setLimit(50_001);

        BizException ex = assertThrows(BizException.class,
                () -> service.listIdsByCondition(dto));

        assertTrue(ex.getMessage().contains("1 到 50000"));
        verify(examUserMapper, never()).selectList(any());
    }

    @Test
    void resetPassword_throwsWhenUserMissing() {
        BizException ex = assertThrows(BizException.class, () -> service.resetPassword(999L, "newpass123"));

        assertTrue(ex.getMessage().contains("账号不存在"));
        verify(examUserMapper, never()).update(any(), any());
        verify(sessionRevoker, never()).revokeExamineeSessions(any());
    }

    @Test
    void resetPassword_writesPlainPassword() {
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        when(examUserMapper.selectById(7L)).thenReturn(user(7L, "stu07", 1));

        service.resetPassword(7L, "newpass123");

        verify(examUserMapper).update(isNull(), any());
        // 密码变了就必须吊销旧会话，否则手上还有没过期 token 的人照样能用
        verify(sessionRevoker).revokeExamineeSessions(7L);
        // 快照里存着密码：必须换成新密码，删掉的话这个人会被判成"账号不存在"
        verify(loginSnapshotCache).put(argThat(s -> "newpass123".equals(s.getPassword())));
    }

    @Test
    void updateStatus_revokesSessionsWhenDisabled() {
        // 网关只读 Redis 不查库：不删会话，被停用的人还能拿旧 token 继续答题
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        when(examUserMapper.selectById(7L)).thenReturn(user(7L, "stu07", 1));

        service.updateStatus(7L, 0);

        verify(sessionRevoker).revokeExamineeSessions(7L);
    }

    @Test
    void updateStatus_keepsSessionsWhenEnabled() {
        // 启用不该踢人：刚解锁就被强制下线属于误伤
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        when(examUserMapper.selectById(7L)).thenReturn(user(7L, "stu07", 1));

        service.updateStatus(7L, 1);

        verify(sessionRevoker, never()).revokeExamineeSessions(any());
    }

    @Test
    void updateStatus_rejectsIllegalStatus() {
        BizException ex = assertThrows(BizException.class, () -> service.updateStatus(7L, 2));

        assertTrue(ex.getMessage().contains("状态只能是"));
        verify(examUserMapper, never()).update(any(), any());
    }

    @Test
    void updateRoleRevokesExistingSessions() {
        ExamUser existing = new ExamUser();
        existing.setId(7L);
        existing.setUsername("stu07");
        existing.setRoleId(1);
        when(examUserMapper.selectById(7L)).thenReturn(existing);
        when(examRoleMapper.selectById(2)).thenReturn(role(2, "teacher_primary"));
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        ExamUserSaveDTO dto = studentDto(null);

        service.update(7L, dto);

        verify(sessionRevoker).revokeExamineeSessions(7L);
        // 角色/姓名/学校都进了登录快照，改完必须按新值重写（不是删掉等回填）
        verify(loginSnapshotCache).put(any(LoginSnapshotCache.Snapshot.class));
    }

    // ----- 年级与角色学段（规则来自 gradeMismatchReason，通过 create 走一遍）-----

    private ExamUserSaveDTO studentDto(String grade) {
        ExamUserSaveDTO dto = new ExamUserSaveDTO();
        dto.setUsername("new_stu_01");
        dto.setRealName("新学生");
        dto.setSchoolName("贵阳市第一中学");
        dto.setCity("贵阳市");
        dto.setCounty("云岩区");
        dto.setGrade(grade);
        dto.setRoleId(2);
        return dto;
    }

    private ExamRole role(int id, String code) {
        ExamRole r = new ExamRole();
        r.setId(id);
        r.setCode(code);
        r.setName(code);
        r.setStatus(1);
        return r;
    }

    @Test
    void create_rejectsJuniorStudentWithPrimaryGrade() {
        // 「初中学生 + 二年级」会入库成合法数据，按年级汇总时凭空多一个不该存在的分组
        when(examUserMapper.selectCount(any())).thenReturn(0L);
        when(examRoleMapper.selectById(2)).thenReturn(role(2, "student_junior"));

        BizException ex = assertThrows(BizException.class, () -> service.create(studentDto("二年级")));

        assertTrue(ex.getMessage().contains("初中学段的年级只能是七~九年级"));
        verify(examUserMapper, never()).insert(any(ExamUser.class));
    }

    @Test
    void create_rejectsPrimaryStudentWithJuniorGrade() {
        when(examUserMapper.selectCount(any())).thenReturn(0L);
        when(examRoleMapper.selectById(2)).thenReturn(role(1, "student_primary"));

        BizException ex = assertThrows(BizException.class, () -> service.create(studentDto("八年级")));

        assertTrue(ex.getMessage().contains("小学学段的年级只能是一~六年级"));
    }

    @Test
    void create_rejectsGradeOnTeacher() {
        // 只有学生才有年级：老师/校长/学校带年级一律拒
        when(examUserMapper.selectCount(any())).thenReturn(0L);
        when(examRoleMapper.selectById(2)).thenReturn(role(3, "teacher_primary"));

        BizException ex = assertThrows(BizException.class, () -> service.create(studentDto("三年级")));

        assertTrue(ex.getMessage().contains("该角色不填写年级"));
    }

    @Test
    void create_allowsEmptyGradeForStudent() {
        // 学生年级允许为空（导入时常见），不能把空值当错
        when(examUserMapper.selectCount(any())).thenReturn(0L);
        when(examRoleMapper.selectById(2)).thenReturn(role(2, "student_junior"));

        service.create(studentDto(null));

        verify(examUserMapper).insert(any(ExamUser.class));
    }

    @Test
    void create_rejectsDuplicateUsername() {
        when(examUserMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> service.create(studentDto("八年级")));

        assertTrue(ex.getMessage().contains("账号已存在"));
    }

    @Test
    void countByCounty_按市和区县两级返回() {
        // 报表「市州明细」往下展开看区县用的分母：同一个市下面按区县分几行
        // ⚠️ mock 的 List 方法默认返回空集合（不是 null），不写这句会被当成缓存命中
        when(regionCountCache.countyCounts(1)).thenReturn(null);
        when(examUserMapper.countByCounty(1)).thenReturn(List.of(
                new CityCountyCountVO("贵阳市", "南明区", 2L),
                new CityCountyCountVO("贵阳市", "云岩区", 3L),
                new CityCountyCountVO("遵义市", "红花岗区", 4L)));

        List<CityCountyCountVO> rows = service.countByCounty(1);

        assertEquals(3, rows.size());
        // 同一市州的区县之和，必须等于「按市州统计」那一行 —— 报表上两处并排显示
        assertEquals(5L, rows.stream()
                .filter(r -> "贵阳市".equals(r.getCity()))
                .mapToLong(CityCountyCountVO::getCount)
                .sum());
    }

    @Test
    void countByCounty_未填区县的行照实返回() {
        // 名单里存在「只填了市、没填区县」的人。实现若把它们过滤掉，
        // 区县之和就会小于市州汇总值，报表上下两行对不上账。
        when(regionCountCache.countyCounts(1)).thenReturn(null);
        when(examUserMapper.countByCounty(1)).thenReturn(List.of(
                new CityCountyCountVO("贵阳市", "南明区", 2L),
                new CityCountyCountVO("贵阳市", null, 1L)));

        List<CityCountyCountVO> rows = service.countByCounty(1);

        assertEquals(2, rows.size());
        assertTrue(rows.stream().anyMatch(r -> r.getCounty() == null));
    }

    @Test
    void countByCounty_缓存命中就不查库() {
        // report 一次首页会调它两次（总览算分母 + 地区表），命中后第二次不该再打库
        when(regionCountCache.countyCounts(1))
                .thenReturn(List.of(new CityCountyCountVO("贵阳市", "南明区", 2L)));

        List<CityCountyCountVO> rows = service.countByCounty(1);

        assertEquals(1, rows.size());
        verify(examUserMapper, never()).countByCounty(any());
    }

    @Test
    void countByCity_未命中时查库并回写缓存() {
        // ⚠️ 同上：null 才代表未命中，不写这句 mock 会返回空集合被当成命中
        when(regionCountCache.cityCounts(1)).thenReturn(null);
        when(examUserMapper.countByCity(1)).thenReturn(List.of(new CityUserCountVO("贵阳市", 5L)));

        List<CityUserCountVO> rows = service.countByCity(1);

        assertEquals(1, rows.size());
        verify(regionCountCache).cacheCityCounts(1, rows);
    }

    @Test
    void updateStatus_人数变了要清地区统计缓存() {
        // 停用的人不算应签，各市州人数立刻就变了 —— 不能等 5 分钟 TTL 自己过期
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        when(examUserMapper.selectById(10L)).thenReturn(user(10L, "stu10", 1));

        service.updateStatus(10L, 0);

        verify(regionCountCache).evictAll();
    }

    @Test
    void countRegionsByIdsDeduplicatesAndDropsNulls() {
        // 缓存 miss（mock 对 List 默认返回空集合，必须显式 stub 成 null 才代表"没命中"）
        when(userRegionCountsCache.get(any())).thenReturn(null);
        when(examUserMapper.countRegionsByIds(List.of(10L, 20L)))
                .thenReturn(List.of(new UserRegionCountVO("贵阳市", "云岩区", 2L)));

        List<UserRegionCountVO> rows =
                service.countRegionsByIds(java.util.Arrays.asList(10L, null, 20L, 10L));

        assertEquals(1, rows.size());
        assertEquals(2L, rows.getFirst().getCount());
    }

    // ------------------------------------------------------------------
    //  登录快照（加快登录）
    // ------------------------------------------------------------------

    @Test
    void login_命中快照就不查库() {
        // 管理员点过「同步到 Redis」之后，登录只该有一次 HGET，不再 selectOne + selectById
        when(loginSnapshotCache.get("stu01")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu01", 7L, "123456", 1, 1, "student_primary", "小学生", "张伟", "一中", "八年级"));
        when(passwordVerifier.matches("123456", "123456")).thenReturn(true);
        when(passwordVerifier.isLegacyHash("123456")).thenReturn(false);
        stubSession("stu01", 7L, "tk");

        ExamLoginVO vo = service.login(loginRequest("stu01", "123456"));

        assertEquals("tk", vo.getToken());
        assertEquals("student_primary", vo.getRoleCode());
        verify(examUserMapper, never()).selectOne(any());
        verify(examUserMapper, never()).selectById(any());
    }

    @Test
    void login_未命中快照时查库但明文不再改写() {
        when(loginSnapshotCache.get("stu02")).thenReturn(null);
        ExamUser person = user(8L, "stu02", 1);
        person.setPassword("123456");
        person.setRealName("李静");
        when(examUserMapper.selectOne(any())).thenReturn(person);
        when(passwordVerifier.matches("123456", "123456")).thenReturn(true);
        when(passwordVerifier.isLegacyHash("123456")).thenReturn(false);
        when(examRoleMapper.selectById(1)).thenReturn(role(1, "student_primary", "小学生"));
        stubSession("stu02", 8L, "tk2");

        ExamLoginVO vo = service.login(loginRequest("stu02", "123456"));

        assertEquals("tk2", vo.getToken());
        verify(examUserMapper, never()).updateById(any(ExamUser.class));
        // 快照仍保存明文密码
        verify(loginSnapshotCache).put(any(LoginSnapshotCache.Snapshot.class));
    }

    @Test
    void login_历史BCrypt成功后回写明文() {
        String legacyHash = "$2a$10$" + "B".repeat(53);
        when(loginSnapshotCache.get("stu03")).thenReturn(new LoginSnapshotCache.Snapshot(
                "stu03", 9L, legacyHash, 1, 1, "student_primary", "小学生", "王芳", "一中", "五年级"));
        when(passwordVerifier.matches("123456", legacyHash)).thenReturn(true);
        when(passwordVerifier.isLegacyHash(legacyHash)).thenReturn(true);
        stubSession("stu03", 9L, "tk3");

        ExamLoginVO vo = service.login(loginRequest("stu03", "123456"));

        assertEquals("tk3", vo.getToken());
        ArgumentCaptor<ExamUser> userCaptor = ArgumentCaptor.forClass(ExamUser.class);
        verify(examUserMapper).updateById(userCaptor.capture());
        assertEquals("123456", userCaptor.getValue().getPassword());
        verify(loginSnapshotCache).put(argThat(snapshot -> "123456".equals(snapshot.getPassword())));
    }

    @Test
    void updateStatus_停用后快照要跟着改成停用() {
        // 快照里有 status：不按新状态重写的话，停用的账号还能凭旧快照登进来
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        when(examUserMapper.selectById(10L)).thenReturn(user(10L, "stu10", 1));

        service.updateStatus(10L, 0);

        verify(loginSnapshotCache).put(argThat(s -> !s.isEnabled()));
    }

    @Test
    void login_快照完整时未命中直接拒绝且不查库() {
        // 同步跑完之后，快照里没有这个账号就等于「名单里没这个人」：
        // 敲错考号的人再多也不该打到数据库
        when(loginSnapshotCache.get("no_such_stu")).thenReturn(null);
        when(loginSnapshotCache.isComplete()).thenReturn(true);

        BizException ex = assertThrows(BizException.class,
                () -> service.login(loginRequest("no_such_stu", "123456")));

        assertTrue(ex.getMessage().contains("账号或密码错误"));
        verify(examUserMapper, never()).selectOne(any());
    }

    @Test
    void login_快照不完整时未命中仍查库() {
        // 从没同步过 / 被写操作弄脏过：不能凭"快照里没有"就判死，必须查库
        when(loginSnapshotCache.get("maybe_stu")).thenReturn(null);
        when(loginSnapshotCache.isComplete()).thenReturn(false);
        when(examUserMapper.selectOne(any())).thenReturn(null);

        assertThrows(BizException.class, () -> service.login(loginRequest("maybe_stu", "123456")));

        verify(examUserMapper).selectOne(any());
    }

    @Test
    void startLoginSnapshotSync_delegatesToAsyncManager() {
        LoginSyncTaskVO task = new LoginSyncTaskVO();
        task.setTaskId("task-1");
        task.setStatus(LoginSyncTaskStatus.PENDING);
        when(loginSnapshotSyncManager.start()).thenReturn(task);

        LoginSyncTaskVO result = service.startLoginSnapshotSync();

        assertEquals("task-1", result.getTaskId());
        assertEquals(LoginSyncTaskStatus.PENDING, result.getStatus());
        verify(loginSnapshotSyncManager).start();
    }

    /** 登录成功要写 Redis 会话：把这条链路需要的返回值都 stub 掉 */
    private void stubSession(String username, Long userId, String token) {
        when(jwtUtils.generate(userId, username, Roles.EXAMINEE)).thenReturn(token);
        when(jwtUtils.getExpireMillis()).thenReturn(1000L);
        when(redis.opsForValue()).thenReturn(valueOperations);
        try {
            when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private ExamLoginRequestDTO loginRequest(String username, String password) {
        ExamLoginRequestDTO request = new ExamLoginRequestDTO();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    private ExamUser user(Long id, String username, Integer roleId) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername(username);
        user.setStatus(1);
        user.setRoleId(roleId);
        return user;
    }

    private ExamRole role(Integer id, String code, String name) {
        ExamRole role = new ExamRole();
        role.setId(id);
        role.setCode(code);
        role.setName(name);
        role.setStatus(1);
        return role;
    }

    private ExamUserImportRowDTO importRow(String username, String roleCode) {
        ExamUserImportRowDTO row = new ExamUserImportRowDTO();
        row.setLineNo(2);
        row.setUsername(username);
        row.setRoleCode(roleCode);
        row.setCity("贵阳市");
        row.setCounty("云岩区");
        row.setSchoolName("测试小学");
        row.setSchoolId("S10");
        return row;
    }

    // ----- 档案摘要缓存（innerUserBrief）：exam/report 批量取人的加速层 -----

    private UserBriefVO brief(Long id, String realName) {
        return new UserBriefVO(id, "stu" + id, realName, "贵阳市第一中学", "贵阳市", "云岩区");
    }

    private ExamUser examUser(Long id, String realName) {
        ExamUser user = new ExamUser();
        user.setId(id);
        user.setUsername("stu" + id);
        user.setRealName(realName);
        user.setSchoolName("贵阳市第一中学");
        user.setCity("贵阳市");
        user.setCounty("云岩区");
        return user;
    }

    @Test
    void listBriefByIds_cacheHitSkipsDb() {
        // 全命中：同一批答卷人第二次取档应该纯走 Redis，一次库都不查
        Map<Long, UserBriefVO> hit = new HashMap<>();
        hit.put(7L, brief(7L, "张三"));
        hit.put(8L, brief(8L, "李四"));
        when(userBriefCache.get(any())).thenReturn(hit);

        List<UserBriefVO> result = service.listBriefByIds(Arrays.asList(8L, 7L, 7L, null));

        assertEquals(2, result.size());
        // 返回必须按 id 排序：入参乱序 + 缓存 Map 无序，不排的话结果不可复现
        assertEquals(7L, result.get(0).getId());
        assertEquals(8L, result.get(1).getId());
        verify(examUserMapper, never()).selectList(any());
        verify(userBriefCache, never()).putAll(any());
    }

    @Test
    void listBriefByIds_missFallsBackToDbAndBackfills() {
        // 7 号在缓存、8 号不在：只查 8 号，查到顺手回填
        Map<Long, UserBriefVO> hit = new HashMap<>();
        hit.put(7L, brief(7L, "张三"));
        when(userBriefCache.get(any())).thenReturn(hit);
        when(examUserMapper.selectList(any())).thenReturn(List.of(examUser(8L, "李四")));

        List<UserBriefVO> result = service.listBriefByIds(List.of(7L, 8L));

        assertEquals(2, result.size());
        assertEquals("李四", result.get(1).getRealName());
        verify(userBriefCache).putAll(argThat(list -> {
            List<UserBriefVO> l = (List<UserBriefVO>) list;
            return l.size() == 1 && l.get(0).getId().equals(8L);
        }));
    }

    @Test
    void listBriefByIds_dbMissNotCachedAsNull() {
        // 库里也查不到的 id：不出现在结果里，也不写进缓存（没有"空档"概念）
        when(userBriefCache.get(any())).thenReturn(new HashMap<>());
        when(examUserMapper.selectList(any())).thenReturn(List.of());

        List<UserBriefVO> result = service.listBriefByIds(List.of(999L));

        assertTrue(result.isEmpty());
        verify(userBriefCache, never()).putAll(any());
    }

    // ----- 地区分布统计缓存（countRegionsByIds）：同一批 id 反复算的加速层 -----

    @Test
    void countRegionsByIds_cacheHitSkipsDb() {
        when(userRegionCountsCache.get(any())).thenReturn(
                List.of(new UserRegionCountVO("贵阳市", "云岩区", 3L)));

        List<UserRegionCountVO> result = service.countRegionsByIds(List.of(7L, 8L));

        assertEquals(1, result.size());
        assertEquals(3L, result.get(0).getCount());
        verify(examUserMapper, never()).countRegionsByIds(any());
        verify(userRegionCountsCache, never()).put(any(), any());
    }

    @Test
    void countRegionsByIds_missQueriesDbAndBackfills() {
        when(userRegionCountsCache.get(any())).thenReturn(null);
        when(examUserMapper.countRegionsByIds(any()))
                .thenReturn(List.of(new UserRegionCountVO("贵阳市", "云岩区", 2L)));

        List<UserRegionCountVO> result = service.countRegionsByIds(Arrays.asList(7L, 8L, 7L, null));

        assertEquals(1, result.size());
        assertEquals(2L, result.get(0).getCount());
        verify(userRegionCountsCache).put(any(), any());
    }

    @Test
    void countRegionsByIds_cacheMissOnRedisFailureStillWorks() {
        // Redis 异常（返回 null）时必须回库，不能把 null 当成"空结果"直接返回
        when(userRegionCountsCache.get(any())).thenReturn(null);
        when(examUserMapper.countRegionsByIds(any())).thenReturn(List.of());

        assertTrue(service.countRegionsByIds(List.of(7L)).isEmpty());
        verify(examUserMapper).countRegionsByIds(any());
    }
}
