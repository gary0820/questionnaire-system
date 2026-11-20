package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserImportRowDTO;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.dto.SchoolIdImportRowRequestDTO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.api.vo.ExamUserImportResultVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.RoleUserCountVO;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.auth.api.vo.UserSchoolIdVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.support.AdminOnly;
import com.guizhou.survey.auth.support.AuthHotDataVersion;
import com.guizhou.survey.auth.support.ExamQuestionnaireSelectionCache;
import com.guizhou.survey.auth.support.LoginSnapshotCache;
import com.guizhou.survey.auth.support.LoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.PasswordVerifier;
import com.guizhou.survey.auth.support.RegionCountCache;
import com.guizhou.survey.auth.support.RegionCountsCache;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.support.UserBriefCache;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.util.UuidUtils;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 答卷者域的全部业务实现 —— 三块：用户端 / 管理员端 / 内部调用，围绕同一张 {@code exam_user}。
 *
 * <p>为什么三块合成一个类：见 {@link ExamUserService} 的类注释。这里只说两件实现上的事：
 * <ul>
 *   <li>合并后 {@code ExamUserMapper} / {@code ExamRoleMapper} 只注入一份，
 *       不再出现「两个实现各拿一套、改了一个忘了另一个」；</li>
 *   <li>三块各自的方法挨在一起，中间用分隔线标出，找逻辑按分区跳，不用在文件间来回翻。</li>
 * </ul>
 *
 * <h3>多表查询一律写 XML</h3>
 * 项目规矩是「单表走 MP，JOIN 手写 XML」。名单那条的<b>分页 SQL 也是手写的</b>
 * （{@code LIMIT} + {@code COUNT} 都在 XML 里），不走 MP 的 {@code PaginationInnerInterceptor}：
 * 分页一旦掺进多表关联，SQL 交给插件去拼就不受控了，出问题只能猜它生成了什么。
 * 代价是分页参数的安全边界要自己兜住（见 {@link #MAX_PAGE_SIZE}）。
 *
 * <p>本服务只用自己拥有的三张表：
 * {@code exam_user}（答卷者）、{@code exam_role}（角色）、
 * {@code exam_role_questionnaire}（角色×问卷映射）。
 * 问卷名与发布状态由 question 服务提供，并按角色缓存供选卷和档案接口使用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamUserServiceImpl implements ExamUserService {

    /** exam_user.status / exam_role.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** 新增时的默认初始密码。密码全程明文入库。 */
    private static final String DEFAULT_PASSWORD = "123456";

    /** Excel 单元格中的换行、制表符和不可见空白不能进入机构身份字段。 */
    private static final Pattern IMPORT_FORMAT_WHITESPACE =
            Pattern.compile("[\\s\\p{Z}\\u200B\\uFEFF]+");

    /** 姓名等展示字段保留普通空格，只移除会导致一条记录变形的控制字符。 */
    private static final Pattern IMPORT_LINE_BREAKS =
            Pattern.compile("[\\r\\n\\t\\u000B\\u000C\\u0085\\u2028\\u2029]+");

    /**
     * 小学学段合法年级（只对 {@code student_*_primary} 生效）。
     *
     * <p>为什么年级要和角色绑死：grade 是统计口径的维度之一，
     * 「初中学生 + 二年级」这种组合一旦入库，按年级汇总时会凭空多出一个不该存在的分组，
     * 而且它看起来是合法数据、事后极难发现。
     *
     * <p>⚠️ 教师/校长/学校<b>不带年级</b>：年级是「学生读几年级」，
     * 非学生身份的学段已经写在角色码里，再挂年级既无统计意义，还会让人误以为教师卷按年级分发。
     */
    private static final Set<String> PRIMARY_GRADES = Set.of(
            "一年级", "二年级", "三年级", "四年级", "五年级", "六年级");

    /** 初中学段合法年级（只对 {@code student_*_junior} 生效） */
    private static final Set<String> JUNIOR_GRADES = Set.of("七年级", "八年级", "九年级");

    /** 单批导入行数上限：与前端 MAX_BATCH 同口径。不信任客户端，一次塞 27 万行进内存会 OOM */
    private static final int MAX_IMPORT_BATCH = 2000;

    /** 批量回显档案时单次 IN 的上限。几万 id 一次拼进去 SQL 文本过长、执行计划膨胀 */
    private static final int BRIEF_BATCH_SIZE = 1000;
    private static final int MAX_REGION_COUNT_IDS = 50_000;

    /**
     * 名单页每页条数上限。
     *
     * <p>分页改成手写 SQL 之后，MP 那个 {@code pagination.setMaxLimit(500)} 就管不到这里了，
     * 这是唯一的闸：不封顶的话，传 {@code size=999999} 就能把整张表拉进内存。
     * 前端 ProTable 的可选项是 10/20/50/100，200 留了一倍余量。
     */
    private static final int MAX_PAGE_SIZE = 200;

    /** 账号前缀命中较少时，先走唯一索引再按主键排序，避免反向扫描整张表。 */
    private static final int SMALL_USER_RESULT_COUNT = 10_000;

    /** 没传 / 传了非法值时的默认每页条数，与前端 ProTable 的默认值一致 */
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper roleQuizMapper;
    private final QuestionClient questionClient;
    private final PasswordVerifier passwordVerifier;
    private final SessionRevoker sessionRevoker;
    private final RegionCountCache regionCountCache;
    private final AuthHotDataVersion hotDataVersion;
    private final LoginSnapshotCache loginSnapshotCache;
    private final LoginSnapshotSyncManager loginSnapshotSyncManager;
    private final ExamQuestionnaireSelectionCache questionnaireSelectionCache;
    private final UserBriefCache userBriefCache;
    /** 按整批 id 的地区分布统计缓存：键是「代次号 + 集合指纹」，见 {@link RegionCountsCache} */
    private final RegionCountsCache userRegionCountsCache;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final OrgScopeService orgScopeService;

    /** 逐行 Bean Validation：@Valid 是整批 fail-fast，我们要"逐行报错"，所以手动调它 */
    private final Validator validator;

    /** 同实例同角色缓存未命中时合并回源，避免开考瞬间放大到数据库和 question 服务。 */
    private final ConcurrentMap<Integer, CompletableFuture<List<ExamRoleQuestionnaireVO.Item>>>
            questionnaireSelectionLoads = new ConcurrentHashMap<>(16);

    // ==================================================================================
    //  一、用户端：答卷者自己的操作
    // ==================================================================================

    // ------------------------------------------------------------------
    // 登录后的「选择问卷」
    //
    // 流程：登录页只填账号密码 → 登录 → 进「选择问卷」页 → 这一页查可答的卷。
    // 账号与角色优先取登录快照；角色问卷清单再查 Redis，未命中才回源 auth 表，
    // 问卷名和发布状态由 question 服务补齐。
    // ------------------------------------------------------------------

    @Override
    public List<ExamRoleQuestionnaireVO.Item> listMyQuestionnaires() {
        // 快照命中时完全不走 exam_user / exam_role；角色和名单写操作会同步刷新或清空快照。
        return publishedQuestionnaires(currentExamIdentity().role());
    }

    /**
     * 用 question 的批量换名接口把问卷中文名拼进每一条。
     *
     * <p>question 不可用时无法核实发布状态，选卷接口应报错，避免开放未发布的问卷。
     */
    private List<ExamRoleQuestionnaireVO.Item> filterPublishedAndFillNames(
            List<ExamRoleQuestionnaireVO.Item> items) {
        return filterPublishedAndFillNames(items, false);
    }

    private List<ExamRoleQuestionnaireVO.Item> filterPublishedAndFillNames(
            List<ExamRoleQuestionnaireVO.Item> items, boolean fresh) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = items.stream()
                .map(ExamRoleQuestionnaireVO.Item::getQuestionnaireId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        try {
            Map<Integer, QuestionnaireBriefDTO> briefs = new HashMap<>();
            for (QuestionnaireBriefDTO brief : (fresh ? questionClient.freshNames(ids) : questionClient.names(ids)).orThrow()) {
                if (brief != null && Integer.valueOf(1).equals(brief.getStatus())) {
                    briefs.put(brief.getId(), brief);
                }
            }
            return items.stream()
                    .filter(item -> briefs.containsKey(item.getQuestionnaireId()))
                    .peek(item -> item.setQuestionnaireName(
                            briefs.get(item.getQuestionnaireId()).getName()))
                    .sorted(Comparator.comparing(
                                    (ExamRoleQuestionnaireVO.Item item) -> {
                                        QuestionnaireBriefDTO brief = briefs.get(item.getQuestionnaireId());
                                        return brief.getSortNo() == null ? Integer.MAX_VALUE : brief.getSortNo();
                                    })
                            .thenComparing(ExamRoleQuestionnaireVO.Item::getQuestionnaireId))
                    .toList();
        } catch (Exception e) {
            log.warn("问卷发布状态校验失败，选卷页按无可用问卷处理：{}", e.getMessage());
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "问卷服务暂不可用，请稍后重试");
        }
    }

    @Override
    public Integer selectQuestionnaire(String token, Integer questionnaireId) {
        LoginUser current = requireExaminee();

        if (questionnaireId == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "请选择问卷");
        }

        ExamRole role = currentExamIdentity().role();

        // ★ 唯一的身份闸：这套卷在不在你这个角色的清单里。
        //   没有它，改一下请求里的 questionnaireId 就能用学生账号把教师卷答掉，
        //   后台按角色统计的数据直接报废。学段已写进角色码（student_primary），
        //   小学学生这个角色根本挂不上初中卷，不需要再单独判学段。
        boolean assigned = publishedQuestionnaires(role).stream()
                .anyMatch(item -> questionnaireId.equals(item.getQuestionnaireId()));
        if (!assigned) {
            throw new BizException(ResultCode.FORBIDDEN, "你的身份不能填写这套问卷，请重新选择");
        }

        // 选定的卷写回会话：之后的答题、交卷都以它为准。
        // 只改会话不落库 —— 「这次选哪套」是这一次会话的事，
        // 落库就成了"这人固定答这套卷"，跟"一个角色可挂多套卷"的设计冲突。
        current.setQuestionnaireId(questionnaireId);
        writeSession(token, current);

        return questionnaireId;
    }

    private List<ExamRoleQuestionnaireVO.Item> roleQuestionnaires(ExamRole role) {
        return roleQuizMapper.selectList(new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                        .eq(ExamRoleQuestionnaire::getRoleId, role.getId())
                        .orderByAsc(ExamRoleQuestionnaire::getQuestionnaireId))
                .stream()
                .map(mapping -> new ExamRoleQuestionnaireVO.Item(
                        role.getId(), mapping.getQuestionnaireId(),
                        role.getCode(), role.getName(), null))
                .toList();
    }

    /** 先查 Redis；未命中时合并同角色回源，查询数据库和 question 服务后回填。 */
    private List<ExamRoleQuestionnaireVO.Item> publishedQuestionnaires(ExamRole role) {
        List<ExamRoleQuestionnaireVO.Item> cached = questionnaireSelectionCache.get(role.getId());
        if (cached != null) {
            return cached;
        }

        CompletableFuture<List<ExamRoleQuestionnaireVO.Item>> loading = new CompletableFuture<>();
        CompletableFuture<List<ExamRoleQuestionnaireVO.Item>> existing =
                questionnaireSelectionLoads.putIfAbsent(role.getId(), loading);
        if (existing != null) {
            try {
                return existing.get(3, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "选卷读取已中断，请稍后重试");
            } catch (TimeoutException e) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "选卷读取繁忙，请稍后重试");
            } catch (ExecutionException e) {
                if (e.getCause() instanceof RuntimeException cause) {
                    throw cause;
                }
                throw new IllegalStateException("选卷回源失败", e.getCause());
            }
        }

        try {
            String version = questionnaireSelectionCache.version();
            ExamRole currentRole = examRoleMapper.selectById(role.getId());
            List<ExamRoleQuestionnaireVO.Item> fresh = currentRole == null || !STATUS_ENABLED.equals(currentRole.getStatus())
                    ? List.of() : filterPublishedAndFillNames(roleQuestionnaires(currentRole));
            questionnaireSelectionCache.put(role.getId(), fresh, version);
            // Do not let requests arriving after this load join its older result.
            questionnaireSelectionLoads.remove(role.getId(), loading);
            loading.complete(fresh);
            return fresh;
        } catch (RuntimeException | Error e) {
            loading.completeExceptionally(e);
            throw e;
        } finally {
            questionnaireSelectionLoads.remove(role.getId(), loading);
        }
    }

    @Override
    public boolean syncRoleQuestionnaires(Integer roleId) {
        ExamRole role = examRoleMapper.selectById(roleId);
        if (role == null || !STATUS_ENABLED.equals(role.getStatus())) {
            questionnaireSelectionCache.state().removeRole(roleId);
            return false;
        }
        String version = questionnaireSelectionCache.version();
        if (version == null) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "问卷正在修改，请稍后重新同步");
        }
        List<ExamRoleQuestionnaireVO.Item> fresh = filterPublishedAndFillNames(roleQuestionnaires(role), true);
        if (!questionnaireSelectionCache.put(roleId, fresh, version)) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "问卷缓存同步失败，请重新执行");
        }
        return true;
    }

    // ------------------------------------------------------------------
    // 登录
    // ------------------------------------------------------------------

    @Override
    public ExamLoginVO login(ExamLoginRequestDTO request) {
        String username = request.getUsername().trim();

        // 先打登录快照：管理员在名单页点过「同步到 Redis」之后，登录只需一次 HGET，
        // 不再 selectOne(username) + selectById(roleId)。单次省的是 2ms，
        // 真正省掉的是开考瞬间几十万人同时登录时压在库上的那批连接。
        LoginSnapshotCache.Snapshot snapshot = loginSnapshotCache.get(username);
        if (snapshot != null) {
            return loginBySnapshot(snapshot, request.getPassword());
        }

        // 快照已经跑过一次全量同步 → 里面没有这个账号，就是"名单里没有他"。
        // 开考时敲错考号的不在少数，这一条把无效查询整个挡在库外（也顺带抹平了
        // 「存在」与「不存在」的响应耗时差，别处再单独做哑哈希就没必要了）。
        // 从没同步过、或写操作把快照弄脏过时 isComplete() 为 false，走下面的查库兜底。
        if (loginSnapshotCache.isComplete()) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        ExamUser person = examUserMapper.selectOne(
                new LambdaQueryWrapper<ExamUser>().eq(ExamUser::getUsername, username));

        // 账号不存在与密码错误给同一句话 —— 区分开等于送人一个账号枚举接口，
        // 27 万份名单里摸出有效学号的成本会低得多。
        if (person == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        String effectivePassword = verifyPassword(person.getId(), person.getPassword(), request.getPassword());
        requireEnabled(person.getStatus());

        // 角色停用要在这里拦，不能只靠登录页藏选项：
        // 登录页是用户刷新之前的快照，角色刚被停用时，停在那页的学生照样会点提交。
        ExamRole role = findEnabledRole(person.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
        }

        // 回填快照：这次查到就是名单当前的样子，下次登录直接命中
        loginSnapshotCache.put(snapshotOf(person, role, effectivePassword));

        return issueToken(person.getId(), person.getUsername(), person.getRealName(),
                person.getSchoolName(), person.getGrade(), role.getCode(), role.getName(), false);
    }

    /** 快照命中时的登录：姓名/角色/学校都在快照里，不再查库 */
    private ExamLoginVO loginBySnapshot(LoginSnapshotCache.Snapshot snapshot, String rawPassword) {
        String effectivePassword = verifyPassword(snapshot.getId(), snapshot.getPassword(), rawPassword);
        requireEnabled(snapshot.getStatus());

        if (!StringUtils.hasText(snapshot.getRoleCode())) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
        }

        // 历史 BCrypt 数据校验成功后回写为明文，快照也要同步降级，
        // 避免缓存里长期保留旧密文。
        if (!Objects.equals(effectivePassword, snapshot.getPassword())) {
            snapshot.setPassword(effectivePassword);
            loginSnapshotCache.put(snapshot);
        }

        return issueToken(snapshot.getId(), snapshot.getUsername(), snapshot.getRealName(),
                snapshot.getSchoolName(), snapshot.getGrade(), snapshot.getRoleCode(), snapshot.getRoleName(), true);
    }

    /**
     * 签发 token + 写会话。快照与查库两条路径共用，免得登录响应拼两遍。
     *
     * <p>{@code fromSnapshot} 只用于日志：一眼能看出这次登录有没有打库 ——
     * 排查"缓存到底生效没有"时，比掐耗时靠谱（密码校验固定 50ms，把差异盖住了）。
     */
    private ExamLoginVO issueToken(Long id, String username, String realName, String schoolName,
                                   String grade, String roleCode, String roleName, boolean fromSnapshot) {
        // 登录只负责验明身份，不选卷。
        // 会话里 questionnaireId 恒为 null，等用户在「选择问卷」页选完，
        // 由 selectQuestionnaire() 校验并写回会话（那才是"卷在不在你角色的清单里"这道闸）。
        String token = jwtUtils.generate(id, username, Roles.EXAMINEE);

        LoginUser session = LoginUser.builder()
                .userId(id)
                .username(username)
                .realName(realName)
                .role(Roles.EXAMINEE)
                .roleCode(roleCode)
                .build();

        writeSession(token, session);

        log.info("[答卷端登录成功] username={} roleCode={} 数据源={}", username, roleCode,
                fromSnapshot ? "Redis快照" : "查库");

        return new ExamLoginVO(token, id, username, realName, roleCode, roleName, null, null, schoolName, grade);
    }

    private void requireEnabled(Integer status) {
        if (!STATUS_ENABLED.equals(status)) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系学校");
        }
    }

    /**
     * 名单行 + 角色 → 快照。密码单独传：历史 BCrypt 可能刚被回写为明文。
     *
     * <p>{@code role} 允许为 null：角色被删或停用的人也要进快照，否则他在快照里"不存在"，
     * 登录会被当成账号不存在（401），而他真正该看到的是"请联系管理员配置角色"（403）。
     * 角色为 null 时 roleCode 留空，由 {@link #loginBySnapshot} 判 403。
     */
    private LoginSnapshotCache.Snapshot snapshotOf(ExamUser person, ExamRole role, String effectivePassword) {
        return new LoginSnapshotCache.Snapshot(person.getUsername(), person.getId(), effectivePassword,
                person.getStatus(), person.getRoleId(),
                role == null ? null : role.getCode(),
                role == null ? null : role.getName(),
                person.getRealName(), person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 刷新恢复身份
    // ------------------------------------------------------------------

    @Override
    public ExamProfileVO profile() {
        LoginUser current = requireExaminee();
        ExamIdentity identity = currentExamIdentity();

        // 复用选卷列表的角色缓存，避免每次恢复档案都请求 question 服务。
        String questionnaireName = null;
        if (current.getQuestionnaireId() != null) {
            try {
                questionnaireName = publishedQuestionnaires(identity.role()).stream()
                        .filter(item -> current.getQuestionnaireId().equals(item.getQuestionnaireId()))
                        .map(ExamRoleQuestionnaireVO.Item::getQuestionnaireName)
                        .filter(StringUtils::hasText)
                        .findFirst().orElse(null);
            } catch (RuntimeException e) {
                // 标题读取失败不影响有效会话的恢复，前端按问卷编号兜底。
                log.warn("[答卷者档案] 获取问卷名称失败 questionnaireId={}", current.getQuestionnaireId(), e);
            }
        }

        return new ExamProfileVO(identity.id(), identity.username(), identity.realName(),
                identity.role().getCode(), identity.role().getName(),
                current.getQuestionnaireId(),
                questionnaireName,
                identity.schoolName(), identity.grade());
    }

    /**
     * 取当前答卷身份。登录快照命中时只读 Redis，避免选卷页和 me 接口在开考高峰逐请求打库。
     * 快照不完整或 Redis 不可用时回源数据库并回填；快照完整但 miss 则按账号不存在处理。
     */
    private ExamIdentity currentExamIdentity() {
        LoginUser current = requireExaminee();
        LoginSnapshotCache.Snapshot snapshot = loginSnapshotCache.get(current.getUsername());
        if (snapshot != null) {
            if (!Objects.equals(current.getUserId(), snapshot.getId())) {
                throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
            }
            requireEnabled(snapshot.getStatus());
            if (snapshot.getRoleId() == null || !StringUtils.hasText(snapshot.getRoleCode())) {
                throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
            }
            ExamRole role = new ExamRole();
            role.setId(snapshot.getRoleId());
            role.setCode(snapshot.getRoleCode());
            role.setName(snapshot.getRoleName());
            role.setStatus(STATUS_ENABLED);
            return new ExamIdentity(snapshot.getId(), snapshot.getUsername(), snapshot.getRealName(),
                    snapshot.getSchoolName(), snapshot.getGrade(), role);
        }

        if (loginSnapshotCache.isComplete()) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        ExamUser person = examUserMapper.selectById(current.getUserId());
        if (person == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }
        requireEnabled(person.getStatus());
        ExamRole role = findEnabledRole(person.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
        }
        loginSnapshotCache.put(snapshotOf(person, role, person.getPassword()));
        return new ExamIdentity(person.getId(), person.getUsername(), person.getRealName(),
                person.getSchoolName(), person.getGrade(), role);
    }

    private record ExamIdentity(Long id, String username, String realName, String schoolName,
                                String grade, ExamRole role) {
    }

    // ------------------------------------------------------------------
    // 登出
    // ------------------------------------------------------------------

    @Override
    public void logout(String token) {
        // 幂等：没有 token 也返回成功（用户在过期后点退出，不该看到红色报错）
        if (token == null || token.isBlank()) {
            return;
        }
        redis.delete(RedisKeys.token(token));
        // 不打印 token：它是当前有效凭证，进了日志等于泄露
        log.info("[答卷端登出] 会话已吊销");
    }

    // ------------------------------------------------------------------
    // 用户端的私有工具
    // ------------------------------------------------------------------

    /**
     * 把会话写进 Redis。
     *
     * <p>格式与后台登录完全一致（key / value / TTL 三件套），
     * 网关只按 LoginUser 解析一次，不区分是哪种登录。
     *
     * <p>登录和「选卷」两处都要写，所以抽出来 —— 只调两次但逻辑一模一样，
     * 复制两份的话改 TTL 时只改一处，另一处就成了 bug。
     *
     * @param token   会话对应的 token（Redis key 由它算出来）
     * @param session 要存的会话快照
     */
    private void writeSession(String token, LoginUser session) {
        try {
            redis.opsForValue().set(RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[答卷端] 会话序列化失败 userId={}", session.getUserId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }
    }

    /**
     * 取当前会话，并确认它是答卷端身份。
     *
     * <p>⚠️ 角色判断一个字都不能省 —— 理由不是「两种角色会重号」，而是端隔离：
     * 答卷端和后台共用同一套 JWT + 同一个网关，只靠 token 里的 role 区分身份。
     * 管理员（或任何非答卷 token）打这些接口，不该拿到学生档案。
     */
    private LoginUser requireExaminee() {
        LoginUser current = UserContext.require();
        if (!Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "当前登录不是答卷账号");
        }
        return current;
    }

    /**
     * 校验密码。密码按业务要求全程明文存储。
     *
     * <p>历史数据可能是 BCrypt 密文。为了不锁死已经登录过的账号，
     * 旧密文仍允许校验一次；成功后立即回写明文，后续只比较明文。
     * 新导入、新增、重置密码均不会再生成任何密文。
     */
    private String verifyPassword(Long userId, String stored, String rawPassword) {
        // 库里没密码（历史数据 / 导入漏了）一律拒绝。
        // 宁可让人找管理员重置，也不能因为"这列是空的"就放行。
        if (!StringUtils.hasText(stored)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        if (!passwordVerifier.matches(rawPassword, stored)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        if (!passwordVerifier.isLegacyHash(stored)) {
            return stored;
        }

        // 旧 BCrypt 记录首次成功登录后降级为明文。只更新 password，不误伤其它字段。
        try {
            ExamUser patch = new ExamUser();
            patch.setId(userId);
            patch.setPassword(rawPassword);
            examUserMapper.updateById(patch);
        } catch (Exception e) {
            // 回写失败不影响本次登录，下次登录仍可按旧密文兼容校验。
            log.warn("[答卷端登录] 历史密码回写明文失败 userId={}", userId, e);
            return stored;
        }
        return rawPassword;
    }

    /**
     * 取启用状态的角色。
     *
     * <p>停用/不存在一律返回 null，由调用方决定怎么处理 ——
     * 登录时是"不能登录"，档案时是"角色名查不到"。
     * 别在这里抛异常，这两个场景需要的处理完全不同。
     */
    private ExamRole findEnabledRole(Integer roleId) {
        if (roleId == null) {
            return null;
        }
        ExamRole role = examRoleMapper.selectById(roleId);
        if (role == null || !STATUS_ENABLED.equals(role.getStatus())) {
            return null;
        }
        return role;
    }

    // ==================================================================================
    //  二、管理员端：管理员维护答卷者名单
    //
    //  名单这条的 JOIN 与分页 SQL 全在 XML（ExamUserMapper.xml）里，理由见类注释。
    //  单表操作仍用 LambdaQueryWrapper：条件是 boolean 重载，false 时不拼 ——
    //  "没传就不限"靠它实现。
    //
    //  <li>JOIN 之后角色中文名由库直接给出</b>，不用先全量捞角色字典建 Map
    //      再在 Java 里逐个 get —— 那样每个请求多一次查库 + 一遍 Stream。
    //  <li>必须是 LEFT JOIN</b>：分库后没有物理外键，role_id 指向的角色可能被删
    //      或导入时写错。这些人必须仍出现在名单里（否则管理员看不到、也没法修），
    //      其 roleCode / roleName 为 null，前端按既定逻辑降级显示 roleId。
    // ==================================================================================

    @Override
    public ExamUserPageVO page(ExamUserPageDTO dto) {
        PermissionChecker.require(PermissionCodes.ROSTER_VIEW);
        List<SchoolScopeVO> schoolScopes = currentSchoolScopes();
        // 1. 分页参数收口。分页插件已经不用了，page < 1、size 越界都不会有人替你纠正 ——
        //    尤其是 size，不封顶的话前端传个 999999 就能把整张表拉进内存。
        int requestedPage = (dto.getPage() == null || dto.getPage() < 1) ? 1 : dto.getPage();
        int pageSize = (dto.getSize() == null || dto.getSize() < 1)
                ? DEFAULT_PAGE_SIZE
                : Math.min(dto.getSize(), MAX_PAGE_SIZE);
        String usernameUpper = null;
        if (StringUtils.hasText(dto.getUsername())) {
            int lastIndex = dto.getUsername().offsetByCodePoints(dto.getUsername().length(), -1);
            int lastCodePoint = dto.getUsername().codePointAt(lastIndex);
            if (lastCodePoint != Character.MAX_CODE_POINT) {
                usernameUpper = dto.getUsername().substring(0, lastIndex)
                        + new String(Character.toChars(lastCodePoint + 1));
            }
        }

        // 2. 先数总数。总数为 0 就直接返回空页，省掉一次注定查不到数据的查询
        long total = schoolScopes == null
                ? examUserMapper.countWithRole(dto, usernameUpper)
                : examUserMapper.countWithRoleScoped(dto, usernameUpper, schoolScopes);
        long totalPages = (total + pageSize - 1) / pageSize;
        int pageNo = (int) Math.min(requestedPage, Math.max(1, totalPages));
        long offset = (long) (pageNo - 1) * pageSize;
        List<ExamUserPageVO.Item> rows = List.of();
        if (total > offset) {
            int limit = (int) Math.min(pageSize, total - offset);
            boolean reverse = offset > total / 2;
            long queryOffset = reverse ? total - offset - limit : offset;
            String pageUpper = total <= SMALL_USER_RESULT_COUNT ? usernameUpper : null;
            List<Long> pageIds = new ArrayList<>(schoolScopes == null
                    ? examUserMapper.selectPageIdsWithRole(
                            dto, queryOffset, limit, reverse, pageUpper, null)
                    : examUserMapper.selectPageIdsWithRoleScoped(
                            dto, queryOffset, limit, reverse, pageUpper, null, schoolScopes));
            if (reverse) {
                Collections.reverse(pageIds);
            }
            if (!pageIds.isEmpty()) {
                rows = examUserMapper.selectPageByIdsWithRole(pageIds);
            }
        }

        ExamUserPageVO vo = new ExamUserPageVO();
        vo.setTotal(total);
        vo.setList(rows);
        return vo;
    }

    @Override
    public List<RoleUserCountVO> countByRole() {
        PermissionChecker.require(PermissionCodes.ANSWER_ROLE_VIEW);
        return examUserMapper.countByRole(currentSchoolScopes());
    }

    @Override
    public Long create(ExamUserSaveDTO dto) {
        PermissionChecker.require(PermissionCodes.ROSTER_ADD);
        requireSchoolAllowed(currentSchoolScopes(), dto.getSchoolId());

        // 1. 账号预检查：uk_username 是数据库最终防线，这里提前返回友好错误
        Long same = examUserMapper.selectCount(new LambdaQueryWrapper<ExamUser>()
                .eq(ExamUser::getUsername, dto.getUsername()));
        if (same != null && same > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号已存在：" + dto.getUsername());
        }

        // 2. 角色必须存在：role_id 没有物理外键，写错也能插，但登录时会"该账号没有角色"
        ExamRole role = examRoleMapper.selectById(dto.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选角色不存在，请刷新页面重试");
        }
        // 3. 年级必须落在角色对应学段：初中学生填"二年级"会让年级维度的统计凭空多一组
        String gradeReason = gradeMismatchReason(role.getCode(), dto.getGrade());
        if (gradeReason != null) {
            throw new BizException(ResultCode.BIZ_ERROR, gradeReason);
        }

        // 4. 落库。id 服务端生成（UuidUtils），密码存明文，status 固定 1
        ExamUser user = new ExamUser();
        user.setId(UuidUtils.nextId());
        user.setUsername(dto.getUsername().trim());
        user.setPassword(StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD);
        user.setRealName(dto.getRealName());
        user.setSchoolName(dto.getSchoolName());
        user.setSchoolId(trimToNull(dto.getSchoolId()));
        user.setCity(dto.getCity());
        user.setCounty(dto.getCounty());
        user.setGrade(dto.getGrade());
        user.setRoleId(dto.getRoleId());
        user.setStatus(1);
        examUserMapper.insert(user);
        regionCountCache.evictAll();
        // 地区也进了"按 id 集合统计"的缓存 —— 换代次，让旧的整批统计立刻作废
        userRegionCountsCache.invalidate();
        // 新增的人必须立刻写进快照：只删不写的话，快照就不再等于全量名单，
        // 「miss 即不存在」的判定会把刚建的账号当成不存在（登录报密码错误）
        loginSnapshotCache.put(snapshotOf(user, role, user.getPassword()));
        userBriefCache.put(briefOf(user));
        hotDataVersion.bumpScopedSummary();
        return user.getId();
    }

    @Override
    public void update(Long id, ExamUserSaveDTO dto) {
        PermissionChecker.require(PermissionCodes.ROSTER_EDIT);
        ExamUser existing = requireUser(id);
        List<SchoolScopeVO> schoolScopes = currentSchoolScopes();
        requireUserInScope(existing, schoolScopes);
        requireSchoolAllowed(schoolScopes, dto.getSchoolId());
        ExamRole role = examRoleMapper.selectById(dto.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选角色不存在，请刷新页面重试");
        }
        // 年级必须落在角色对应学段（改角色忘了改年级 = 初中生挂个"二年级"）
        String gradeReason = gradeMismatchReason(role.getCode(), dto.getGrade());
        if (gradeReason != null) {
            throw new BizException(ResultCode.BIZ_ERROR, gradeReason);
        }
        // 用 LambdaUpdateWrapper 显式 set，而不是 updateById 传实体：
        // 实体走 NOT_NULL 策略，null 字段会被跳过 —— 那"把姓名删空"这种操作就永远不生效。
        // 这里空白转 null 后照样写进去，才能真正清空。
        // ⛔ 不 set username（改账号等于换人）、⛔ 不 set password（密码走独立重置接口）、
        //    不 set status（状态走 updateStatus，一个入口只干一件事）
        boolean schoolChanged = !Objects.equals(trimToNull(existing.getSchoolName()), trimToNull(dto.getSchoolName()))
                || !Objects.equals(trimToNull(existing.getCity()), trimToNull(dto.getCity()))
                || !Objects.equals(trimToNull(existing.getCounty()), trimToNull(dto.getCounty()));
        boolean updateSchoolId = dto.isSchoolIdPresent() || schoolChanged;
        String schoolId = dto.isSchoolIdPresent() ? trimToNull(dto.getSchoolId()) : null;
        int updated = examUserMapper.update(null, new LambdaUpdateWrapper<ExamUser>()
                .eq(ExamUser::getId, id)
                .set(ExamUser::getRealName, trimToNull(dto.getRealName()))
                .set(ExamUser::getSchoolName, trimToNull(dto.getSchoolName()))
                .set(updateSchoolId, ExamUser::getSchoolId, schoolId)
                .set(ExamUser::getCity, trimToNull(dto.getCity()))
                .set(ExamUser::getCounty, trimToNull(dto.getCounty()))
                .set(ExamUser::getGrade, trimToNull(dto.getGrade()))
                .set(ExamUser::getRoleId, dto.getRoleId()));
        ensureUpdated(updated);
        // 地区、角色都可能被改 —— 两者都会改变各市州/区县的应签人数
        regionCountCache.evictAll();
        // 地区也进了"按 id 集合统计"的缓存 —— 换代次，让旧的整批统计立刻作废
        userRegionCountsCache.invalidate();
        // 姓名/学校/年级/角色都进了登录快照 —— 直接按改后的值重写这一条
        // （早先是删掉等下次登录回填，但删掉会让人在快照里"不存在"，
        //  配上「miss 即不存在」的判定就成了误拒）
        // ⚠️ 先存旧 roleId 再改 existing：下面要拿它判断"角色变了没有"，改早了就永远相等
        Integer previousRoleId = existing.getRoleId();
        existing.setRealName(trimToNull(dto.getRealName()));
        existing.setSchoolName(trimToNull(dto.getSchoolName()));
        if (updateSchoolId) {
            existing.setSchoolId(schoolId);
        }
        existing.setCity(trimToNull(dto.getCity()));
        existing.setCounty(trimToNull(dto.getCounty()));
        existing.setGrade(trimToNull(dto.getGrade()));
        existing.setRoleId(dto.getRoleId());
        loginSnapshotCache.put(snapshotOf(existing, role, existing.getPassword()));
        // 姓名/学校/市/区县都在档案摘要里 —— 同样按改后的值重写，不删
        userBriefCache.put(briefOf(existing));
        hotDataVersion.bumpScopedSummary();
        // 角色变了意味着"能答哪些卷"变了，旧会话里的选题权限已经不对，必须踢掉重来
        if (!Objects.equals(previousRoleId, dto.getRoleId())) {
            sessionRevoker.revokeExamineeSessions(id);
        }
        log.info("[名单编辑] id={} roleId={}", id, dto.getRoleId());
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        PermissionChecker.require(PermissionCodes.ROSTER_STATUS);
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ResultCode.BIZ_ERROR, "状态只能是 1（启用）或 0（停用）");
        }
        ExamUser user = requireUser(id);
        requireUserInScope(user, currentSchoolScopes());
        int updated = examUserMapper.update(null, new LambdaUpdateWrapper<ExamUser>()
                .eq(ExamUser::getId, id)
                .set(ExamUser::getStatus, status));
        ensureUpdated(updated);
        // 停用的人不算应签（统计口径带 status=1），人数变了
        regionCountCache.evictAll();
        // 地区也进了"按 id 集合统计"的缓存 —— 换代次，让旧的整批统计立刻作废
        userRegionCountsCache.invalidate();
        // 状态也在快照里 —— 按新状态重写这一条。停用后快照里 status=0，
        // 登录照样查得到人、报「账号已停用」，而不是被当成"不存在"
        user.setStatus(status);
        loginSnapshotCache.put(snapshotOf(user, findEnabledRole(user.getRoleId()), user.getPassword()));
        hotDataVersion.bumpScopedSummary();
        // 停用必须踢掉在线会话：网关只读 Redis、不查库，不删的话这个人
        // 还能拿着旧 token 继续答题，一直到 token 自然过期为止
        if (status == 0) {
            sessionRevoker.revokeExamineeSessions(id);
        }
        log.info("[名单启停] id={} status={}", id, status);
    }

    @Override
    public void resetPassword(Long id, String rawPassword) {
        PermissionChecker.require(PermissionCodes.ROSTER_RESET);
        ExamUser user = requireUser(id);
        requireUserInScope(user, currentSchoolScopes());
        // 只 set password：不碰 status（那是 updateStatus 的事）、不碰资料。
        // 明文写入是有意的 —— 系统不再生成 BCrypt 密文，
        // 所以这里绝不能先算一次哈希，否则和 create 的语义就不一致了。
        int updated = examUserMapper.update(null, new LambdaUpdateWrapper<ExamUser>()
                .eq(ExamUser::getId, id)
                .set(ExamUser::getPassword, rawPassword));
        ensureUpdated(updated);
        // 密码变了，旧会话就不该继续有效 —— 否则知道旧密码的人
        // 只要手上还有一个没过期的 token，改密码就等于没改
        sessionRevoker.revokeExamineeSessions(id);
        // 快照里存着密码 —— 用新密码重写这一条。删掉的话，配上「miss 即不存在」
        // 的判定，这个人会被直接判成账号不存在（401），而他其实只是刚被重置了密码
        loginSnapshotCache.put(snapshotOf(user, findEnabledRole(user.getRoleId()), rawPassword));
        // 只记 id，不记密码：日志会被收集、转发、长期留存
        log.info("[重置密码] id={}", id);
    }

    /** 按 id 取人，取不到就抛业务异常（编辑 / 启停 / 重置密码共用）。 */
    private ExamUser requireUser(Long id) {
        ExamUser user = (id == null) ? null : examUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号不存在，可能已被删除");
        }
        return user;
    }

    /** null 表示全部机构；受限账号始终返回至少一个授权学校，否则失败关闭。 */
    private List<SchoolScopeVO> currentSchoolScopes() {
        LoginUser actor = UserContext.require();
        if (hasUnrestrictedDataScope(actor)) {
            return null;
        }
        List<SchoolScopeVO> scopes = orgScopeService.schoolsForScope();
        if (scopes.isEmpty()) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号没有可维护的学校范围");
        }
        return scopes;
    }

    private boolean hasUnrestrictedDataScope(LoginUser actor) {
        return Boolean.TRUE.equals(actor.getSuperAdmin())
                || DataScope.fromCode(actor.getDataScope()) == DataScope.ALL;
    }

    private void requireUserInScope(ExamUser user, List<SchoolScopeVO> scopes) {
        if (!schoolAllowed(scopes, user.getSchoolId())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作非授权学校的名单");
        }
    }

    private void requireSchoolAllowed(List<SchoolScopeVO> scopes, String schoolId) {
        if (!schoolAllowed(scopes, schoolId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能维护授权学校的数据");
        }
    }

    private boolean schoolAllowed(List<SchoolScopeVO> scopes, String schoolId) {
        if (scopes == null) {
            return true;
        }
        return scopes.stream().anyMatch(scope -> Objects.equals(scope.getSchoolId(), schoolId));
    }

    private void ensureUpdated(int updated) {
        if (updated == 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号不存在，可能已被删除");
        }
    }

    // ------------------------------------------------------------------
    // 批量导入名单
    //
    // 前端已经把 CSV 解析成行、按 ≤2000 行切好，这里只做"校验 + 落库"。
    // 逐行独立：一行不合格只记它自己，其余照进，不整批回滚。
    // ------------------------------------------------------------------

    @Override
    public ExamUserImportResultVO importUsers(List<ExamUserImportRowDTO> rows, boolean skipExisting) {
        PermissionChecker.require(PermissionCodes.ROSTER_IMPORT);
        ExamUserImportResultVO result = new ExamUserImportResultVO();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        if (rows.size() > MAX_IMPORT_BATCH) {
            throw new BizException(ResultCode.BIZ_ERROR, "单批最多 " + MAX_IMPORT_BATCH + " 行，请分批提交");
        }
        List<SchoolScopeVO> schoolScopes = currentSchoolScopes();
        // ① 角色字典 code -> id，只取启用角色（停用的角色不让人往里导）
        Map<String, Integer> roleIdByCode = new HashMap<>();
        examRoleMapper.selectList(new LambdaQueryWrapper<ExamRole>()
                        .eq(ExamRole::getStatus, STATUS_ENABLED))
                .forEach(role -> roleIdByCode.put(role.getCode(), role.getId()));

        // ② 逐行校验 + 批内去重
        Map<String, ExamUserImportRowDTO> pending = new LinkedHashMap<>();
        for (ExamUserImportRowDTO row : rows) {
            if (row == null) {
                result.addError(null, null, "导入行不能为空");
                continue;
            }
            // 页面导入和直接调用接口都必须经过同一道清理，不能依赖上传文件是否规范。
            normalizeImportRow(row);
            Set<ConstraintViolation<ExamUserImportRowDTO>> violations = validator.validate(row);
            if (!violations.isEmpty()) {
                result.addError(row.getLineNo(), row.getUsername(),
                        violations.iterator().next().getMessage());
                continue;
            }
            if (!roleIdByCode.containsKey(row.getRoleCode())) {
                result.addError(row.getLineNo(), row.getUsername(),
                        "角色码不存在或已停用：" + row.getRoleCode());
                continue;
            }
            if (!schoolAllowed(schoolScopes, row.getSchoolId())) {
                result.addError(row.getLineNo(), row.getUsername(), "无权导入当前学校的数据");
                continue;
            }
            // 年级要落在角色对应学段：CSV 是最容易塞进"初中学生 + 二年级"的入口
            String gradeReason = gradeMismatchReason(row.getRoleCode(), row.getGrade());
            if (gradeReason != null) {
                result.addError(row.getLineNo(), row.getUsername(), gradeReason);
                continue;
            }
            // 同一批里账号重复：后者覆盖前者，只留一条日志（不算失败）
            if (pending.put(row.getUsername().trim(), row) != null) {
                log.warn("[名单导入] 批内账号重复，后一行生效：username={}, line={}",
                        row.getUsername(), row.getLineNo());
            }
        }
        if (pending.isEmpty()) {
            return result;
        }

        // 同一个学校 ID 在一个批次里只能对应一套学校/地区；换行、空格、全半角、
        // 简称/全称或地区写法不同时，统一改写为本批首次出现的身份，不拦截导入。
        normalizeBatchSchoolIdentities(pending);
        alignExistingSchoolIdentities(pending);
        if (pending.isEmpty()) {
            return result;
        }

        // ③ 一次查出这批里已存在的账号 —— 2000 行逐条查就是 2000 次往返，这里只查 1 次
        Map<String, ExamUser> existingByUsername = new HashMap<>();
        examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                        .in(ExamUser::getUsername, pending.keySet()))
                .forEach(user -> existingByUsername.put(user.getUsername(), user));

        // ④ 分流：不存在的插入；存在的按需覆盖
        List<ExamUser> toInsert = new ArrayList<>();
        List<ExamUser> toUpdate = new ArrayList<>();
        for (ExamUserImportRowDTO row : pending.values()) {
            Integer roleId = roleIdByCode.get(row.getRoleCode());
            ExamUser exists = existingByUsername.get(row.getUsername().trim());

            if (exists == null) {
                ExamUser user = new ExamUser();
                user.setId(UuidUtils.nextId());
                user.setUsername(row.getUsername().trim());
                // 密码只对新建行生效：留空用默认 123456，明文保存
                user.setPassword(StringUtils.hasText(row.getPassword()) ? row.getPassword() : DEFAULT_PASSWORD);
                user.setRealName(trimToNull(row.getRealName()));
                user.setSchoolName(trimToNull(row.getSchoolName()));
                user.setSchoolId(trimToNull(row.getSchoolId()));
                user.setCity(trimToNull(row.getCity()));
                user.setCounty(trimToNull(row.getCounty()));
                user.setGrade(trimToNull(row.getGrade()));
                user.setRoleId(roleId);
                user.setStatus(STATUS_ENABLED);
                toInsert.add(user);
            } else if (!schoolAllowed(schoolScopes, exists.getSchoolId())) {
                result.addError(row.getLineNo(), row.getUsername(), "账号已存在且不属于授权学校");
            } else if (skipExisting) {
                // 续传重试：库内已存在就一个字段都不动
                result.setSkipped(result.getSkipped() + 1);
            } else {
                // 覆盖：只写名单带来的字段，空白一律 null —— 空单元格不能把库里已有值清空。
                // ⛔ 不带 password（密码走独立重置接口）、⛔ 不带 status（管理员手动停用的开关）、
                // ⛔ 不改 username（这里回填原值，仅作为 upsert 的冲突键）
                ExamUser update = new ExamUser();
                update.setId(exists.getId());
                update.setUsername(exists.getUsername());
                // status 是 NOT NULL；upsert 的候选插入值必须给原状态，
                // 但更新子句不会写 status，所以停用账号不会被重新启用。
                update.setStatus(exists.getStatus());
                update.setRealName(trimToNull(row.getRealName()));
                update.setSchoolName(trimToNull(row.getSchoolName()));
                update.setSchoolId(trimToNull(row.getSchoolId()));
                update.setCity(trimToNull(row.getCity()));
                update.setCounty(trimToNull(row.getCounty()));
                update.setGrade(trimToNull(row.getGrade()));
                update.setRoleId(roleId);
                toUpdate.add(update);
            }
        }

        // ⑤ 落库：正常情况下一条多行 SQL 完成整批写入；数据库拒绝整批时再降级逐条写，
        //    继续保留原来的逐行错误回显能力。
        ImportWriteResult writeResult = writeImportRows(toInsert, toUpdate, skipExisting, result);
        int inserted = writeResult.inserted();
        int updated = writeResult.updated();
        List<Long> touchedIds = writeResult.touchedIds();

        // ⑥ 计数一律用"实际成功数"：toInsert.size() 是打算插多少，不等于插成了多少
        result.setImported(inserted);
        result.setUpdated(updated);
        // 导入动辄几万人，各市州人数全变了 —— 一行没写成功就不用清
        if (inserted + updated > 0) {
            regionCountCache.evictAll();
            // 地区也进了"按 id 集合统计"的缓存 —— 换代次，让旧的整批统计立刻作废
            userRegionCountsCache.invalidate();
            refreshSnapshots(touchedIds);
            hotDataVersion.bumpScopedSummary();
        }
        log.info("[名单导入] 本批 {} 行 → 新增 {}、覆盖 {}、跳过 {}、失败 {}",
                rows.size(), inserted, updated, result.getSkipped(), result.getFailed());
        return result;
    }

    @Override
    public ExamUserImportResultVO importSchoolIds(List<SchoolIdImportRowRequestDTO> rows) {
        PermissionChecker.require(PermissionCodes.ROSTER_IMPORT);
        ExamUserImportResultVO result = new ExamUserImportResultVO();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        if (rows.size() > MAX_IMPORT_BATCH) {
            throw new BizException(ResultCode.BIZ_ERROR, "单批最多 " + MAX_IMPORT_BATCH + " 行，请分批提交");
        }
        List<SchoolScopeVO> scopes = currentSchoolScopes();
        Set<String> allowedSchoolIds = scopes == null ? null : scopes.stream()
                .map(SchoolScopeVO::getSchoolId).collect(Collectors.toSet());
        Map<String, SchoolIdImportRowRequestDTO> pending = new LinkedHashMap<>();
        for (SchoolIdImportRowRequestDTO row : rows) {
            if (row == null) {
                result.addError(null, null, "补录行不能为空");
                continue;
            }
            row.setUsername(compactImportValue(row.getUsername()));
            row.setSchoolId(compactImportValue(row.getSchoolId()));
            Set<ConstraintViolation<SchoolIdImportRowRequestDTO>> violations = validator.validate(row);
            if (!violations.isEmpty()) {
                result.addError(row.getLineNo(), row.getUsername(), violations.iterator().next().getMessage());
                continue;
            }
            String username = row.getUsername().trim();
            SchoolIdImportRowRequestDTO previous = pending.putIfAbsent(username, row);
            if (previous != null) {
                if (previous.getSchoolId().trim().equals(row.getSchoolId().trim())) {
                    result.setSkipped(result.getSkipped() + 1);
                } else {
                    result.addError(row.getLineNo(), username, "账号重复且学校ID不一致");
                }
            }
        }
        if (pending.isEmpty()) {
            return result;
        }
        Map<String, ExamUser> users = new HashMap<>(pending.size());
        List<String> usernames = new ArrayList<>(pending.keySet());
        for (int from = 0; from < usernames.size(); from += BRIEF_BATCH_SIZE) {
            List<String> batch = usernames.subList(from, Math.min(from + BRIEF_BATCH_SIZE, usernames.size()));
            examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                            .select(ExamUser::getId, ExamUser::getUsername, ExamUser::getSchoolId,
                                    ExamUser::getSchoolName, ExamUser::getCity, ExamUser::getCounty)
                            .in(ExamUser::getUsername, batch))
                    .forEach(user -> users.put(user.getUsername(), user));
        }
        Map<SchoolIdUpdateGroup, List<SchoolIdUpdate>> groups = new LinkedHashMap<>();
        for (Map.Entry<String, SchoolIdImportRowRequestDTO> entry : pending.entrySet()) {
            ExamUser user = users.get(entry.getKey());
            SchoolIdImportRowRequestDTO row = entry.getValue();
            if (user == null || allowedSchoolIds != null && !allowedSchoolIds.contains(user.getSchoolId())) {
                result.addError(row.getLineNo(), entry.getKey(), "账号不存在或不在授权范围内");
                continue;
            }
            String schoolId = row.getSchoolId().trim();
            if (schoolId.equals(user.getSchoolId())) {
                result.setSkipped(result.getSkipped() + 1);
                continue;
            }
            SchoolIdUpdateGroup group = new SchoolIdUpdateGroup(
                    schoolId, user.getCity(), user.getCounty(), user.getSchoolName());
            groups.computeIfAbsent(group, ignored -> new ArrayList<>()).add(new SchoolIdUpdate(row, user));
        }
        // 按目标编码及原学校分组，更新时再次匹配学校信息，避免并发转校后写错编码。
        Map<String, SchoolIdentity> targetIdentities = normalizeSchoolIdBackfillIdentities(groups);
        for (Map.Entry<SchoolIdUpdateGroup, List<SchoolIdUpdate>> entry : groups.entrySet()) {
            SchoolIdUpdateGroup group = entry.getKey();
            List<SchoolIdUpdate> updates = entry.getValue();
            SchoolIdentity targetIdentity = targetIdentities.get(group.schoolId());
            for (int from = 0; from < updates.size(); from += BRIEF_BATCH_SIZE) {
                List<SchoolIdUpdate> batch = updates.subList(from, Math.min(from + BRIEF_BATCH_SIZE, updates.size()));
                LambdaUpdateWrapper<ExamUser> query = new LambdaUpdateWrapper<ExamUser>()
                        .in(ExamUser::getId, batch.stream().map(item -> item.user().getId()).toList())
                        .set(ExamUser::getSchoolId, group.schoolId())
                        .set(ExamUser::getSchoolName, targetIdentity.schoolName())
                        .set(ExamUser::getCity, targetIdentity.city())
                        .set(ExamUser::getCounty, targetIdentity.county());
                if (group.city() == null) { query.isNull(ExamUser::getCity); }
                else { query.apply("CAST(city AS BINARY) = CAST({0} AS BINARY)", group.city()); }
                if (group.county() == null) { query.isNull(ExamUser::getCounty); }
                else { query.apply("CAST(county AS BINARY) = CAST({0} AS BINARY)", group.county()); }
                if (group.schoolName() == null) { query.isNull(ExamUser::getSchoolName); }
                else { query.apply("CAST(school_name AS BINARY) = CAST({0} AS BINARY)", group.schoolName()); }
                try {
                    int changed = examUserMapper.update(null, query);
                    if (changed == batch.size()) {
                        result.setUpdated(result.getUpdated() + changed);
                    } else {
                        for (SchoolIdUpdate item : batch) {
                            ExamUser current = examUserMapper.selectById(item.user().getId());
                            if (current != null && group.schoolId().equals(current.getSchoolId())
                                    && Objects.equals(group.city(), current.getCity())
                                    && Objects.equals(group.county(), current.getCounty())
                                    && Objects.equals(group.schoolName(), current.getSchoolName())) {
                                result.setUpdated(result.getUpdated() + 1);
                            } else {
                                result.addError(item.row().getLineNo(), item.row().getUsername(), "学校信息已变更，请重试");
                            }
                        }
                    }
                } catch (RuntimeException exception) {
                    log.warn("[学校ID补录] 批量更新失败，数量={}", batch.size(), exception);
                    batch.forEach(item -> result.addError(item.row().getLineNo(), item.row().getUsername(),
                            "写入失败，请检查数据后重试"));
                }
            }
        }
        return result;
    }

    private record SchoolIdUpdateGroup(String schoolId, String city, String county, String schoolName) { }
    private record SchoolIdUpdate(SchoolIdImportRowRequestDTO row, ExamUser user) { }
    private record SchoolIdentity(String city, String county, String schoolName) { }
    private record SchoolIdentityKey(String city, String county, String schoolName) { }

    @Override
    public List<UserSchoolIdVO> schoolIds(List<Long> userIds) {
        LoginUser actor = UserContext.require();
        if (!Roles.ADMIN.equals(actor.getRole()) || !PermissionChecker.has(actor, PermissionCodes.ANSWER_EXPORT)) {
            throw new BizException(ResultCode.FORBIDDEN, "没有权限导出答卷数据");
        }
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        if (userIds.size() > BRIEF_BATCH_SIZE) {
            throw new BizException(ResultCode.BIZ_ERROR, "单批最多查询1000个用户");
        }
        List<Long> ids = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        List<SchoolScopeVO> scopes = currentSchoolScopes();
        Set<String> allowedSchoolIds = scopes == null ? null : scopes.stream()
                .map(SchoolScopeVO::getSchoolId).collect(Collectors.toSet());
        List<ExamUser> users = examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                .select(ExamUser::getId, ExamUser::getSchoolId, ExamUser::getSchoolName,
                        ExamUser::getCity, ExamUser::getCounty)
                .in(ExamUser::getId, ids));
        for (ExamUser user : users) {
            if (allowedSchoolIds != null && !allowedSchoolIds.contains(user.getSchoolId())) {
                throw new BizException(ResultCode.FORBIDDEN, "无权操作非授权学校的名单");
            }
        }
        return users.stream().map(user -> new UserSchoolIdVO(user.getId(), user.getSchoolId())).toList();
    }

    /**
     * 批量写入导入行，失败时降级为逐条写入。
     *
     * <p>2000 行逐条 insert/update 会产生 2000 次数据库往返，是导入慢的主要原因。
     * 正常路径改为一条多行 upsert 后，一批通常只需一次数据库写；只有整条 SQL 被
     * 数据约束拒绝时才回退到逐条模式，保证仍能指出具体失败账号。
     */
    private ImportWriteResult writeImportRows(List<ExamUser> toInsert, List<ExamUser> toUpdate,
                                              boolean skipExisting, ExamUserImportResultVO result) {
        if (skipExisting) {
            if (toInsert.isEmpty()) {
                return new ImportWriteResult(0, 0, List.of());
            }
            try {
                examUserMapper.batchInsert(toInsert);
                return new ImportWriteResult(toInsert.size(), 0, idsOf(toInsert));
            } catch (Exception e) {
                log.warn("[名单导入] 批量插入失败，降级为逐条写入：rows={}", toInsert.size(), e);
                return writeOneByOne(toInsert, List.of(), result);
            }
        }

        List<ExamUser> upsertRows = new ArrayList<>(toInsert.size() + toUpdate.size());
        upsertRows.addAll(toInsert);
        upsertRows.addAll(toUpdate);
        if (upsertRows.isEmpty()) {
            return new ImportWriteResult(0, 0, List.of());
        }
        try {
            examUserMapper.batchUpsert(upsertRows);
            return new ImportWriteResult(toInsert.size(), toUpdate.size(), idsOf(upsertRows));
        } catch (Exception e) {
            log.warn("[名单导入] 批量写入失败，降级为逐条写入：rows={}", upsertRows.size(), e);
            return writeOneByOne(toInsert, toUpdate, result);
        }
    }

    /**
     * 清理 Excel 带来的格式空白。
     *
     * <p>机构名称、地区、学校ID和角色码按“紧凑文本”保存；例如
     * {@code 关岭县\n永宁镇小学} 会变成 {@code 关岭县永宁镇小学}。
     * 否则同一个 school_id 会因为隐藏换行被机构同步识别成多个学校。
     */
    private void normalizeImportRow(ExamUserImportRowDTO row) {
        row.setUsername(compactImportValue(row.getUsername()));
        row.setPassword(singleLineImportValue(row.getPassword()));
        row.setRealName(singleLineImportValue(row.getRealName()));
        row.setRoleCode(compactImportValue(row.getRoleCode()));
        row.setSchoolName(compactImportValue(row.getSchoolName()));
        row.setGrade(compactImportValue(row.getGrade()));
        row.setCity(compactImportValue(row.getCity()));
        row.setCounty(compactImportValue(row.getCounty()));
        row.setSchoolId(compactImportValue(row.getSchoolId()));
    }

    private String compactImportValue(String value) {
        return value == null ? null : IMPORT_FORMAT_WHITESPACE.matcher(value).replaceAll("");
    }

    private String singleLineImportValue(String value) {
        return value == null ? null : IMPORT_LINE_BREAKS.matcher(value).replaceAll("").trim();
    }

    /**
     * 清洗一个批次内同一学校 ID 的名称与地区。
     *
     * <p>以本批首次出现的身份为准，把同一 school_id 的后续行直接改写成同一套
     * 市州、区县、学校名称；空格、换行、全半角、简称/全称差异都不再拦截导入。
     */
    private void normalizeBatchSchoolIdentities(Map<String, ExamUserImportRowDTO> pending) {
        Map<String, List<ExamUserImportRowDTO>> rowsBySchoolId = new LinkedHashMap<>();
        Map<String, Map<SchoolIdentityKey, SchoolIdentity>> variantsBySchoolId = new LinkedHashMap<>();
        for (ExamUserImportRowDTO row : pending.values()) {
            rowsBySchoolId.computeIfAbsent(row.getSchoolId(), ignored -> new ArrayList<>()).add(row);
            SchoolIdentity identity = schoolIdentity(row);
            variantsBySchoolId.computeIfAbsent(row.getSchoolId(), ignored -> new LinkedHashMap<>())
                    .putIfAbsent(schoolIdentityKey(identity), identity);
        }

        for (Map.Entry<String, List<ExamUserImportRowDTO>> entry : rowsBySchoolId.entrySet()) {
            SchoolIdentity canonical = variantsBySchoolId.get(entry.getKey()).values().iterator().next();
            if (variantsBySchoolId.get(entry.getKey()).size() > 1) {
                log.info("[名单导入] 学校ID {} 在本批有 {} 种名称/地区写法，已统一为 {}",
                        entry.getKey(), variantsBySchoolId.get(entry.getKey()).size(),
                        describeSchoolIdentity(canonical));
            }
            entry.getValue().forEach(row -> applySchoolIdentity(row, canonical));
        }
    }

    /**
     * 与数据库现有学校身份对齐。
     *
     * <p>库里已有学校 ID 时以库内身份为准，直接用库内名称和地区覆盖导入行，
     * 保证后续机构同步只有一个身份；库里没有该 ID 时才保留本批首次出现的身份。
     */
    private void alignExistingSchoolIdentities(Map<String, ExamUserImportRowDTO> pending) {
        Set<String> schoolIds = pending.values().stream()
                .map(ExamUserImportRowDTO::getSchoolId)
                .collect(Collectors.toSet());
        Map<String, List<SchoolIdentity>> existingBySchoolId = loadExistingSchoolIdentities(schoolIds);
        if (existingBySchoolId.isEmpty()) {
            return;
        }

        for (Map.Entry<String, List<SchoolIdentity>> entry : existingBySchoolId.entrySet()) {
            String schoolId = entry.getKey();
            List<SchoolIdentity> existingVariants = entry.getValue();
            if (existingVariants.size() > 1) {
                log.warn("[名单导入] 学校ID {} 在库中已有 {} 种名称/地区写法，本次统一使用 {}",
                        schoolId, existingVariants.size(), describeSchoolIdentity(existingVariants.getFirst()));
            }

            SchoolIdentity existing = existingVariants.getFirst();
            pending.values().stream()
                    .filter(row -> schoolId.equals(row.getSchoolId()))
                    .forEach(row -> applySchoolIdentity(row, existing));
        }
    }

    /** 补录学校 ID 时同步清洗学校名称和地区，库内已有身份优先。 */
    private Map<String, SchoolIdentity> normalizeSchoolIdBackfillIdentities(
            Map<SchoolIdUpdateGroup, List<SchoolIdUpdate>> groups) {
        if (groups.isEmpty()) {
            return Map.of();
        }
        Map<String, SchoolIdentity> targets = new LinkedHashMap<>();
        for (SchoolIdUpdateGroup group : groups.keySet()) {
            SchoolIdentity identity = new SchoolIdentity(group.city(), group.county(), group.schoolName());
            targets.putIfAbsent(group.schoolId(), identity);
        }

        Map<String, List<SchoolIdentity>> existingBySchoolId =
                loadExistingSchoolIdentities(targets.keySet());
        for (Map.Entry<String, List<SchoolIdentity>> entry : existingBySchoolId.entrySet()) {
            List<SchoolIdentity> existingVariants = entry.getValue();
            if (existingVariants.size() > 1) {
                log.warn("[学校ID补录] 学校ID {} 在库中已有 {} 种名称/地区写法，本次统一使用 {}",
                        entry.getKey(), existingVariants.size(),
                        describeSchoolIdentity(existingVariants.getFirst()));
            }
            targets.put(entry.getKey(), existingVariants.getFirst());
        }
        return targets;
    }

    private Map<String, List<SchoolIdentity>> loadExistingSchoolIdentities(Set<String> schoolIds) {
        if (schoolIds == null || schoolIds.isEmpty()) {
            return Map.of();
        }
        List<String> ids = new ArrayList<>(schoolIds);
        Map<String, List<SchoolIdentity>> result = new LinkedHashMap<>();
        for (int from = 0; from < ids.size(); from += BRIEF_BATCH_SIZE) {
            List<String> batch = ids.subList(from, Math.min(from + BRIEF_BATCH_SIZE, ids.size()));
            List<ExamineeOrgRow> rows = examUserMapper.listSchoolIdentities(batch);
            if (rows == null) {
                continue;
            }
            for (ExamineeOrgRow row : rows) {
                SchoolIdentity identity = new SchoolIdentity(
                        row.getCity(), row.getCounty(), row.getSchoolName());
                result.computeIfAbsent(row.getSchoolId(), ignored -> new ArrayList<>()).add(identity);
            }
        }
        return result;
    }

    private SchoolIdentity schoolIdentity(ExamUserImportRowDTO row) {
        return new SchoolIdentity(row.getCity(), row.getCounty(), row.getSchoolName());
    }

    private SchoolIdentityKey schoolIdentityKey(SchoolIdentity identity) {
        return new SchoolIdentityKey(normalizeIdentityValue(identity.city()),
                normalizeIdentityValue(identity.county()), normalizeIdentityValue(identity.schoolName()));
    }

    private String normalizeIdentityValue(String value) {
        String compact = compactImportValue(value);
        return compact == null ? "" : Normalizer.normalize(compact, Normalizer.Form.NFKC);
    }

    private void applySchoolIdentity(ExamUserImportRowDTO row, SchoolIdentity identity) {
        row.setCity(identity.city());
        row.setCounty(identity.county());
        row.setSchoolName(identity.schoolName());
    }

    private String describeSchoolIdentity(SchoolIdentity identity) {
        return displayIdentityValue(identity.city()) + " / "
                + displayIdentityValue(identity.county()) + " / "
                + displayIdentityValue(identity.schoolName());
    }

    private String displayIdentityValue(String value) {
        return StringUtils.hasText(value) ? value : "空";
    }

    private ImportWriteResult writeOneByOne(List<ExamUser> toInsert, List<ExamUser> toUpdate,
                                            ExamUserImportResultVO result) {
        int inserted = 0;
        List<Long> touchedIds = new ArrayList<>(toInsert.size() + toUpdate.size());
        for (ExamUser user : toInsert) {
            try {
                examUserMapper.insert(user);
                inserted++;
                touchedIds.add(user.getId());
            } catch (Exception e) {
                log.error("[名单导入] 插入失败：username={}", user.getUsername(), e);
                result.addError(null, user.getUsername(), "写入失败，请检查数据后重试");
            }
        }
        int updated = 0;
        for (ExamUser update : toUpdate) {
            try {
                ExamUser current = examUserMapper.selectById(update.getId());
                if (current == null) {
                    result.addError(null, update.getUsername(), "账号不存在，请重新导入");
                    continue;
                }
                boolean schoolChanged = update.getSchoolName() != null
                        && !Objects.equals(update.getSchoolName(), current.getSchoolName())
                        || update.getCity() != null && !Objects.equals(update.getCity(), current.getCity())
                        || update.getCounty() != null && !Objects.equals(update.getCounty(), current.getCounty());
                examUserMapper.update(null, new LambdaUpdateWrapper<ExamUser>()
                        .eq(ExamUser::getId, update.getId())
                        .set(update.getRealName() != null, ExamUser::getRealName, update.getRealName())
                        .set(update.getSchoolName() != null, ExamUser::getSchoolName, update.getSchoolName())
                        .set(update.getCity() != null, ExamUser::getCity, update.getCity())
                        .set(update.getCounty() != null, ExamUser::getCounty, update.getCounty())
                        .set(update.getGrade() != null, ExamUser::getGrade, update.getGrade())
                        .set(update.getSchoolId() != null || schoolChanged, ExamUser::getSchoolId, update.getSchoolId())
                        .set(ExamUser::getRoleId, update.getRoleId()));
                updated++;
                touchedIds.add(update.getId());
            } catch (Exception e) {
                log.error("[名单导入] 覆盖失败：id={}", update.getId(), e);
                result.addError(null, String.valueOf(update.getId()), "更新失败，请检查数据后重试");
            }
        }
        return new ImportWriteResult(inserted, updated, touchedIds);
    }

    private List<Long> idsOf(List<ExamUser> users) {
        return users.stream().map(ExamUser::getId).toList();
    }

    @Override
    public LoginSyncTaskVO startLoginSnapshotSync() {
        PermissionChecker.require(PermissionCodes.ROSTER_SYNC);
        if (!hasUnrestrictedDataScope(UserContext.require())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅全部机构范围可以重建登录快照");
        }
        return loginSnapshotSyncManager.start();
    }

    @Override
    public LoginSyncTaskVO getLoginSnapshotSyncTask(String taskId) {
        PermissionChecker.require(PermissionCodes.ROSTER_SYNC);
        if (!hasUnrestrictedDataScope(UserContext.require())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅全部机构范围可以查看登录快照同步任务");
        }
        return loginSnapshotSyncManager.get(taskId);
    }

    /**
     * 按 id 重写这些人的登录快照 + 档案摘要（导入用）。
     *
     * <p>为什么要重查一遍而不是拿导入行直接拼：覆盖场景构造的是只含改动字段的 patch，
     * 没有 username / password / status，拼出来的快照是缺的。重查一次
     * （单条 {@code IN} 查询，最多 2000 个 id）换来快照与库完全一致。
     */
    private void refreshSnapshots(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        // 角色字典只有几行，一次查全，省掉每条一次 selectById
        Map<Integer, ExamRole> roles = examRoleMapper.selectList(null).stream()
                .collect(Collectors.toMap(ExamRole::getId, role -> role, (first, second) -> first));
        List<LoginSnapshotCache.Snapshot> snapshots = new ArrayList<>(ids.size());
        List<UserBriefVO> briefs = new ArrayList<>(ids.size());
        for (ExamUser user : examUserMapper.selectBatchIds(ids)) {
            ExamRole role = roles.get(user.getRoleId());
            boolean roleUsable = role != null && STATUS_ENABLED.equals(role.getStatus());
            snapshots.add(snapshotOf(user, roleUsable ? role : null, user.getPassword()));
            // 导入覆盖会改姓名/学校/地区 —— brief 缓存里那条必须跟着换，否则
            // exam/report 拿到的永远是旧档案
            briefs.add(briefOf(user));
        }
        loginSnapshotCache.writeBatch(snapshots);
        userBriefCache.putAll(briefs);
    }

    /** exam_user 行 → 跨服务档案摘要（正好是 innerUserBrief select 的那 6 列） */
    private static UserBriefVO briefOf(ExamUser user) {
        return new UserBriefVO(user.getId(), user.getUsername(), user.getRealName(),
                user.getSchoolName(), user.getSchoolId(), user.getCity(), user.getCounty());
    }


    /** 导入用：去首尾空白，空串/纯空白一律转 null（空单元格不覆盖库里已有值） */
    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    /**
     * 年级与角色不匹配时返回原因，匹配返回 null。
     *
     * <p>规则来自角色 code 的后缀，不额外加字典字段：
     * <ul>
     *   <li><b>只有 {@code student_*} 才有年级</b>：教师/校长/学校不带年级 ——
     *       年级是「学生读几年级」，老师的身份已经由角色表达的学段说清了，
     *       再挂个「二年级」既没有统计意义，还会让人误以为教师卷按年级分发</li>
     *   <li>{@code student_*_primary} → 一~六年级；{@code student_*_junior} → 七~九年级</li>
     *   <li>学生的年级为空放行（允许只填到学段），将来若有高中角色也不会被卡住</li>
     * </ul>
     *
     * <p>前端已按角色过滤下拉，这里是最后一道防线：直接打接口、改包都绕不过去。
     */
    private static String gradeMismatchReason(String roleCode, String grade) {
        String normalized = trimToNull(grade);
        String code = roleCode == null ? "" : roleCode;
        if (!code.startsWith("student_")) {
            return normalized == null ? null : "该角色不填写年级，请清空：" + normalized;
        }
        if (code.endsWith("_primary")) {
            return normalized == null || PRIMARY_GRADES.contains(normalized)
                    ? null : "小学学段的年级只能是一~六年级，不能填：" + normalized;
        }
        if (code.endsWith("_junior")) {
            return normalized == null || JUNIOR_GRADES.contains(normalized)
                    ? null : "初中学段的年级只能是七~九年级，不能填：" + normalized;
        }
        return null;
    }

    // ==================================================================================
    //  三、内部调用：给 report 筛人 + 批量补人名（/inner/user/ids、/inner/user/brief）
    //
    //  两个方法配套使用，顺序固定：先 listIdsByCondition 筛出"有哪些人"，
    //  再 listBriefByIds 把这批 id 换成人名/学校/地区。
    //  合在一个接口里返回摘要固然省一次调用，但那样"筛"和"取档"就绑死了 ——
    //  调用方只想筛人不必拉档案，只想要档案时也不必再带一遍筛选条件。
    // ==================================================================================

    @Override
    public List<Long> listIdsByCondition(ExamUserIdQueryDTO dto) {
        validateIdPage(dto);

        // 1. 五个条件全空一律拒。不带条件的"筛选"等于全表，这个接口就没意义了。
        //    ⚠️ questionnaireId 必须算进"至少一个"：report 算整卷应签名单时只传问卷 id、
        //    不带姓名/市/区县，漏了这条新用法会被直接拒掉。
        boolean hasQuestionnaire = dto.getQuestionnaireId() != null;
        boolean hasRealName = StringUtils.hasText(dto.getRealName());
        boolean hasCity = StringUtils.hasText(dto.getCity());
        boolean hasCounty = StringUtils.hasText(dto.getCounty());
        boolean hasSchoolName = StringUtils.hasText(dto.getSchoolName());
        if (!hasQuestionnaire && !hasRealName && !hasCity && !hasCounty && !hasSchoolName) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "请至少填写问卷、姓名、市、区县、学校中的一个条件");
        }

        // 2. 持久层分流（项目规约：单表走 MP，出 JOIN 才写 XML）：
        //    · 带 questionnaireId → 要查 exam_role_questionnaire 反查角色，走 XML；
        //    · 不带 → 纯单表筛选，走 LambdaQueryWrapper，与改造前逐字一致。
        //    这不是「同一条 SQL 的两种条件」，而是两件事（「按卷找应签」vs「按人找 id」），
        //    所以各写各的、各自演进 —— 也就不存在"两处条件必须一致"的漂移问题。
        //
        //    大批量调用使用 afterId + limit 做键集分页；不传 limit 时兼容旧的全量调用。
        List<Long> ids = dto.getQuestionnaireId() != null
                ? examUserMapper.selectIdsByQuestionnaire(dto)
                : selectIdsByProfile(dto);
        log.info("[内部筛id] questionnaireId={} realName={} city={} county={} → 命中 {} 人",
                dto.getQuestionnaireId(), dto.getRealName(), dto.getCity(), dto.getCounty(), ids.size());
        return ids;
    }

    @Override
    public List<CityUserCountVO> countByCity(Integer questionnaireId) {
        // 口径必须与 listIdsByCondition 传问卷时严格一致（status=1 且角色挂到这套卷），
        // 否则「各市州人数之和」会和「应签总数」对不上，报表的分子分母自相矛盾。
        // 分组在库里做：几万个应签人只返回几十行，不把 id 搬回 Java 再逐个查地区。
        //
        // report 一次首页会调它两次（总览算分母 + 地区表），一千万名单实测 1.1 秒，
        // 走缓存后这两次只剩一次查库 —— 名单没变时结果是一样的，没必要算两遍。
        List<CityUserCountVO> cached = regionCountCache.cityCounts(questionnaireId);
        if (cached != null) {
            return cached;
        }
        List<CityUserCountVO> rows = examUserMapper.countByCity(questionnaireId);
        regionCountCache.cacheCityCounts(questionnaireId, rows);
        log.info("[内部按市州统计] questionnaireId={} → {} 个市州", questionnaireId, rows.size());
        return rows;
    }

    @Override
    public List<CityCountyCountVO> countByCounty(Integer questionnaireId) {
        // 与 countByCity 同一条 JOIN、同一个 WHERE，只多分一层区县：
        // 口径一漂移，市州行和区县行就对不上账，而报表上它们是并排显示的。
        List<CityCountyCountVO> cached = regionCountCache.countyCounts(questionnaireId);
        if (cached != null) {
            return cached;
        }
        List<CityCountyCountVO> rows = examUserMapper.countByCounty(questionnaireId);
        regionCountCache.cacheCountyCounts(questionnaireId, rows);
        log.info("[内部按区县统计] questionnaireId={} → {} 个区县", questionnaireId, rows.size());
        return rows;
    }

    /**
     * 按姓名 / 市 / 区县筛 id —— 纯单表，走 MyBatis-Plus。
     *
     * <p>规约要求单表不用 XML，所以这一支留在 MP；与改造前的老逻辑逐字一致
     * （不过滤 status、不 JOIN），保证答卷记录页那批调用零影响。
     *
     * <p>与 {@code selectIdsByQuestionnaire} 是两件不同的事：一个是「按人筛」，
     * 一个是「按卷找应签」，所以不刻意合并成一条 SQL。
     */
    private List<Long> selectIdsByProfile(ExamUserIdQueryDTO dto) {
        LambdaQueryWrapper<ExamUser> wrapper = new LambdaQueryWrapper<ExamUser>()
                // 只取主键一列：要摘要请另调 /inner/user/brief，password 连查都不查
                .select(ExamUser::getId)
                .likeRight(StringUtils.hasText(dto.getRealName()),
                        ExamUser::getRealName, dto.getRealName())
                .eq(StringUtils.hasText(dto.getCity()), ExamUser::getCity, dto.getCity())
                .eq(StringUtils.hasText(dto.getCounty()), ExamUser::getCounty, dto.getCounty())
                .likeRight(StringUtils.hasText(dto.getSchoolName()),
                        ExamUser::getSchoolName, dto.getSchoolName())
                .gt(dto.getAfterId() != null, ExamUser::getId, dto.getAfterId())
                .orderByAsc(ExamUser::getId);
        // limit 已在 validateIdPage 中收口为最多 50000 的整数，不存在拼接注入。
        if (dto.getLimit() != null) {
            wrapper.last("LIMIT " + dto.getLimit());
        }
        return examUserMapper.selectList(wrapper)
                .stream().map(ExamUser::getId).toList();
    }

    private void validateIdPage(ExamUserIdQueryDTO dto) {
        if (dto.getAfterId() != null && dto.getAfterId() < 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "afterId 不能为负数");
        }
        if (dto.getLimit() != null && (dto.getLimit() < 1 || dto.getLimit() > 50_000)) {
            throw new BizException(ResultCode.BIZ_ERROR, "limit 必须在 1 到 50000 之间");
        }
    }

    @Override
    public List<UserBriefVO> listBriefByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }

        // 去重去空：一份问卷里同一个人可能交过多次（每次提交一行），
        // 直接 IN 会让列表白白膨胀几倍
        List<Long> distinctIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return List.of();
        }

        // 先走缓存：同一批答卷人会被反复取档（导出、报表下钻都是同一份名单），
        // 第二次起就是纯 Redis HMGET，不再碰库。miss 的才进库，查到顺手回填。
        Map<Long, UserBriefVO> cached = userBriefCache.get(distinctIds);
        List<Long> missed = distinctIds.stream()
                .filter(id -> !cached.containsKey(id))
                .toList();

        List<UserBriefVO> result = new ArrayList<>(distinctIds.size());
        result.addAll(cached.values());

        if (!missed.isEmpty()) {
            List<UserBriefVO> fromDb = new ArrayList<>(missed.size());
            // 分批查：单批 1000 条时 SQL 文本只有几十 KB，MySQL 解析和主键定位都还很快；
            // 一次塞几万个会顶到 max_allowed_packet 边缘，且执行计划退化
            for (int from = 0; from < missed.size(); from += BRIEF_BATCH_SIZE) {
                List<Long> batch = missed.subList(
                        from, Math.min(from + BRIEF_BATCH_SIZE, missed.size()));

                // 只 select 用到的 6 列 —— password 连查都不查，比"查了不放进 VO"更彻底
                examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                                .select(ExamUser::getId, ExamUser::getUsername, ExamUser::getRealName,
                                        ExamUser::getSchoolName, ExamUser::getCity, ExamUser::getCounty)
                                .in(ExamUser::getId, batch)
                                .orderByAsc(ExamUser::getId))
                        .forEach(u -> fromDb.add(briefOf(u)));
            }
            // 入库的顺手写进缓存：下次同一批人就是全命中。
            // 这里的写失败没有"误拒"风险（miss 只是回查库），不需要状态键兜底
            if (!fromDb.isEmpty()) {
                userBriefCache.putAll(fromDb);
            }
            result.addAll(fromDb);
        }

        // 入参顺序不可控、又是"缓存 + 分批查"两路合的，排一次让返回结果可复现
        result.sort(Comparator.comparing(UserBriefVO::getId));
        return result;
    }

    @Override
    public List<UserRegionCountVO> countRegionsByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> distinctIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.size() > MAX_REGION_COUNT_IDS) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "单次最多统计 " + MAX_REGION_COUNT_IDS + " 个用户");
        }
        if (distinctIds.isEmpty()) {
            return List.of();
        }
        // 同一批答卷 id 会被报告反复统计（刷新页面、多张图表共用名单），
        // 命中缓存就不用再跑 5 万 id 的 GROUP BY
        List<UserRegionCountVO> cached = userRegionCountsCache.get(distinctIds);
        if (cached != null) {
            return cached;
        }
        List<UserRegionCountVO> result = examUserMapper.countRegionsByIds(distinctIds);
        userRegionCountsCache.put(distinctIds, result);
        return result;
    }

    private record ImportWriteResult(int inserted, int updated, List<Long> touchedIds) {
    }
}
