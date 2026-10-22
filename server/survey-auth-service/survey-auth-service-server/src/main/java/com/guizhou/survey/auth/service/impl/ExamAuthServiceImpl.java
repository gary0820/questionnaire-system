package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.service.ExamAuthService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;

/**
 * 答卷端认证实现。
 *
 * <p><b>⚠️ 2026-10-22：已摘除对 question 服务的全部调用。</b>
 * 原因：question 是另一个人的服务，auth 不应依赖它尚未交付的接口。
 * 因此现在本服务只用自己拥有的三张表：
 * {@code exam_user}（答卷者）、{@code exam_role}（角色）、
 * {@code exam_role_questionnaire}（角色×问卷映射）。
 *
 * <p>被摘掉的三处，以及摘掉后的降级行为：
 * <ul>
 *   <li>登录页级联（{@link #groups()}）：原来要 question 的「已发布问卷清单」才知道
 *       每套卷叫什么、发布没。现在没有数据源，<b>整个方法返回空列表</b> ——
 *       前端表现为「暂无可用问卷」，登录页暂时无法选卷。
 *       恢复方式：question 提供 <code>GET /inner/questionnaire/published</code> 后，
 *       照 git 历史里本方法的原实现接回（只需再过滤一次 status=1）。</li>
 *   <li>登录校验：原来要问 question「这套卷是否存在且已发布」。现在只保留
 *       <b>本地能判的那道闸</b> —— 这套卷在不在你这个角色的映射清单里
 *       （{@code exam_role_questionnaire}）。"已发布"这一条只能等 question 提供，
 *       <b>当前不校验</b>，意味着理论上能答到一套草稿卷 —— 恢复前别对外放量。</li>
 *   <li>档案回显（{@link #profile()}）：原来要 question 的问卷名。现在直接给 null，
 *       前端原有降级逻辑会显示「问卷 #id」，会话本身不受影响。</li>
 * </ul>
 *
 * <p>⛔ 恢复时不要原地改回来：先把 question 的 {@code QuestionClient} 契约拿回来，
 * 再在 auth-server 的 pom 里加回 {@code survey-question-service-client} 依赖，
 * 并恢复 {@code AuthConfig} 上的 {@code @EnableFeignClients} 扫描包。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamAuthServiceImpl implements ExamAuthService {

    /** exam_user.status / exam_role.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** BCrypt 密文的固定特征：$2a$ / $2b$ / $2y$ 开头，全长 60 */
    private static final int BCRYPT_LENGTH = 60;

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper roleQuizMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    // ------------------------------------------------------------------
    // 登录页两级下拉
    // ------------------------------------------------------------------

    @Override
    public List<ExamQuestionnaireGroupVO> groups() {
        // ⚠️ 2026-10-22：原实现会先查启用的角色 + 角色×问卷映射，再调 question 的
        // GET /inner/questionnaire/published 拿「每套卷叫什么、发布没」，最后按角色分组。
        // question 那部分代码已随该服务一并移除（不碰别人的服务），
        // 于是没有任何地方能回答「这套卷叫什么、是不是已发布」。
        //
        // 为什么返回空列表，而不是拿映射表里的 id 拼一个「问卷 #3」：
        //   ① 名字是假的，学生会看到一个系统里并不存在的称呼；
        //   ② 更要紧的是 status 判不了 —— 草稿卷、已归档卷都会出现在下拉里，
        //      后台录题录到一半学生就能选到，这是最典型的上线事故。
        // 空列表至少是「诚实且安全」的降级：前端显示「暂无可用问卷」。
        //
        // 恢复：question 提供 /inner/questionnaire/published 后，
        // 参照 git 历史（415c168 之前那一版）把原实现接回来，只是把 Feign 换回来。
        return List.of();
    }

    // ------------------------------------------------------------------
    // 登录
    // ------------------------------------------------------------------

    @Override
    public ExamLoginVO login(ExamLoginRequestDTO request) {
        String username = request.getUsername().trim();

        ExamUser person = examUserMapper.selectOne(
                new LambdaQueryWrapper<ExamUser>().eq(ExamUser::getUsername, username));

        // 账号不存在与密码错误给同一句话 —— 区分开等于送人一个账号枚举接口，
        // 27 万份名单里摸出有效学号的成本会低得多。
        if (person == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        verifyPassword(person, request.getPassword());

        if (!STATUS_ENABLED.equals(person.getStatus())) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系学校");
        }

        // 角色停用要在这里拦，不能只靠登录页藏选项：
        // 登录页是用户刷新之前的快照，角色刚被停用时，停在那页的学生照样会点提交。
        ExamRole role = findEnabledRole(person.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
        }

        // ⚠️ 2026-10-22：原来这里会调 question 的 /inner/questionnaire/brief 确认
        // 「这套卷存在且已发布」。该服务里的这部分代码已移除，这一条当前无法校验。
        // 影响：只要这套卷在本角色的映射里（下面那道闸），即使它在后台还是草稿状态
        // 也能登进来答。恢复前不要对外放量；恢复方式见类注释。
        Integer questionnaireId = request.getQuestionnaireId();

        // ★ 唯一的身份闸：这套卷在不在你这个角色的清单里。
        //   没有它，改一下请求里的 questionnaireId 就能用学生账号把教师卷答掉，
        //   后台按角色统计的数据直接报废。学段已写进角色码（student_primary），
        //   小学学生这个角色根本挂不上初中卷，不需要再单独判学段。
        Long mapped = roleQuizMapper.selectCount(
                new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                        .eq(ExamRoleQuestionnaire::getRoleId, role.getId())
                        .eq(ExamRoleQuestionnaire::getQuestionnaireId, questionnaireId));
        if (mapped == null || mapped == 0) {
            throw new BizException(ResultCode.FORBIDDEN, "你的身份不能填写这套问卷，请重新选择");
        }

        String token = jwtUtils.generate(person.getId(), person.getUsername(), Roles.EXAMINEE);

        LoginUser session = LoginUser.builder()
                .userId(person.getId())
                .username(person.getUsername())
                .realName(person.getRealName())
                .role(Roles.EXAMINEE)
                .roleCode(role.getCode())
                // 存「这次选了哪套」—— 一个角色可以挂多套卷，人在登录页自己挑
                .questionnaireId(questionnaireId)
                .build();

        // 会话格式与后台登录完全一致（key / value / TTL 三件套），
        // 网关只按 LoginUser 解析一次，不区分是哪种登录。
        try {
            redis.opsForValue().set(RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[答卷端登录] 会话序列化失败 userId={}", session.getUserId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }

        log.info("[答卷端登录成功] username={} roleCode={} questionnaireId={}",
                person.getUsername(), role.getCode(), questionnaireId);

        return new ExamLoginVO(token, person.getId(), person.getUsername(), person.getRealName(),
                role.getCode(), role.getName(), questionnaireId, null,
                person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 刷新恢复身份
    // ------------------------------------------------------------------

    @Override
    public ExamProfileVO profile() {
        LoginUser current = UserContext.require();

        // ⚠️ 这个判断一个字都不能省。
        // LoginUser.userId 对答卷者是 exam_user.id，对后台账号是 sys_user.id ——
        // 两张表的主键会重号。不先看 role 就 selectById，
        // 管理员（或任何非答卷 token）打这个接口会拿到同 id 那个学生的档案。
        if (!Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "当前登录不是答卷账号");
        }

        ExamUser person = examUserMapper.selectById(current.getUserId());

        // 会话还在、名单里的人却被删了或停用了：按登录失效处理。
        // 这里刻意不返回空档案 —— 前端拿到空壳会以为还登录着，
        // 然后卡在一张没有题目的页面上，比直接踢回登录页难查得多。
        if (person == null || !STATUS_ENABLED.equals(person.getStatus())) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        // ⚠️ 2026-10-22：原来这里要问 question 拿问卷名（后台改名后学生刷新能立刻看到新名字）。
        // 该服务那部分代码已移除，现在直接给 null —— 前端原有降级逻辑会显示「问卷 #id」。
        // 会话本身是有效的，不该因为显示不出一个标题就把人踢回登录页。
        String questionnaireName = null;

        ExamRole role = findEnabledRole(person.getRoleId());

        return new ExamProfileVO(person.getId(), person.getUsername(), person.getRealName(),
                // roleCode 用会话快照：它是登录那一刻定下的身份，不该因后台改角色而漂移
                current.getRoleCode(),
                role == null ? null : role.getName(),
                current.getQuestionnaireId(),
                questionnaireName,
                person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 登出 / 内部工具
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

    /**
     * 校验密码 —— 懒加密的实现就在这里。
     *
     * <p>库里的 password 列可能是两种形态：
     * <ul>
     *   <li><b>明文</b>（批量导入的统一初始密码 123456）：字符串直接比，
     *       通过后<b>立刻加密写回库</b>，这个人下次登录起就走 BCrypt 分支；</li>
     *   <li><b>BCrypt 密文</b>：走 {@code matches}。</li>
     * </ul>
     *
     * <p>为什么不"首次登录强制改密"：27 万中小学生集中答题，
     * 强制改密会制造大量"忘了自己改的是什么"的工单。
     * 加密写回对用户完全透明 —— 他仍然用 123456 登录，只是库里不再是明文。
     */
    private void verifyPassword(ExamUser person, String rawPassword) {
        String stored = person.getPassword();

        // 库里没密码（历史数据 / 导入漏了）一律拒绝。
        // 宁可让人找管理员重置，也不能因为"这列是空的"就放行。
        if (!StringUtils.hasText(stored)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        if (stored.length() == BCRYPT_LENGTH && stored.startsWith("$2")) {
            if (!passwordEncoder.matches(rawPassword, stored)) {
                throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
            }
            return;
        }

        // 走到这里说明还是明文初始密码
        if (!stored.equals(rawPassword)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        // 就地升级成 BCrypt。只 new 一个带 id + password 的壳去 updateById ——
        // MyBatis-Plus 默认只更新非 null 字段，不会误伤 real_name / role_id；
        // createTime / updateTime 标了 updateStrategy = NEVER，不会被拼进 UPDATE。
        try {
            ExamUser patch = new ExamUser();
            patch.setId(person.getId());
            patch.setPassword(passwordEncoder.encode(rawPassword));
            examUserMapper.updateById(patch);
        } catch (Exception e) {
            // 升级失败不影响本次登录 —— 密码本身是对的，大不了下次再走一遍明文比对
            log.warn("[答卷端登录] 密码升级为 BCrypt 失败 userId={}", person.getId(), e);
        }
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
}
