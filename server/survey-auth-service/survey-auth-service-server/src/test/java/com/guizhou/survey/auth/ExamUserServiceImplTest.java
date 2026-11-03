package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.support.RegionCountCache;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.service.impl.ExamUserServiceImpl;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.api.client.QuestionClient;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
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
    private PasswordEncoder passwordEncoder;
    @Mock
    private SessionRevoker sessionRevoker;
    @Mock
    private RegionCountCache regionCountCache;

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
        UserContext.set(LoginUser.builder().userId(1L).username("admin").role(Roles.ADMIN).build());
    }

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void resetPassword_rejectsViewer() {
        // 只读账号不能改别人的密码：网关只校验"登录了没"，这道闸是唯一防线
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.VIEWER).build());

        BizException ex = assertThrows(BizException.class, () -> service.resetPassword(7L, "newpass123"));

        assertTrue(ex.getMessage().contains("只读账号"));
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
        verify(examUserMapper).update(isNull(), any());
        verify(sessionRevoker, never()).revokeExamineeSessions(any());
    }

    @Test
    void resetPassword_writesPlainPassword() {
        // exam_user 是"明文 + 首次登录懒升级"，所以这里绝不能先算一次哈希
        when(examUserMapper.update(isNull(), any())).thenReturn(1);

        service.resetPassword(7L, "newpass123");

        verify(examUserMapper).update(isNull(), any());
        verify(passwordEncoder, never()).encode(any());
        // 密码变了就必须吊销旧会话，否则手上还有没过期 token 的人照样能用
        verify(sessionRevoker).revokeExamineeSessions(7L);
    }

    @Test
    void updateStatus_revokesSessionsWhenDisabled() {
        // 网关只读 Redis 不查库：不删会话，被停用的人还能拿旧 token 继续答题
        when(examUserMapper.update(isNull(), any())).thenReturn(1);

        service.updateStatus(7L, 0);

        verify(sessionRevoker).revokeExamineeSessions(7L);
    }

    @Test
    void updateStatus_keepsSessionsWhenEnabled() {
        // 启用不该踢人：刚解锁就被强制下线属于误伤
        when(examUserMapper.update(isNull(), any())).thenReturn(1);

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
        existing.setRoleId(1);
        when(examUserMapper.selectById(7L)).thenReturn(existing);
        when(examRoleMapper.selectById(2)).thenReturn(role(2, "teacher_primary"));
        when(examUserMapper.update(isNull(), any())).thenReturn(1);
        ExamUserSaveDTO dto = studentDto(null);

        service.update(7L, dto);

        verify(sessionRevoker).revokeExamineeSessions(7L);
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

        service.updateStatus(10L, 0);

        verify(regionCountCache).evictAll();
    }

    @Test
    void countRegionsByIdsDeduplicatesAndDropsNulls() {
        when(examUserMapper.countRegionsByIds(List.of(10L, 20L)))
                .thenReturn(List.of(new UserRegionCountVO("贵阳市", "云岩区", 2L)));

        List<UserRegionCountVO> rows =
                service.countRegionsByIds(java.util.Arrays.asList(10L, null, 20L, 10L));

        assertEquals(1, rows.size());
        assertEquals(2L, rows.getFirst().getCount());
    }
}
