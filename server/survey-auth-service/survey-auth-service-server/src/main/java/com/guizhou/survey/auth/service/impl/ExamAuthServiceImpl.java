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
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.vo.QuestionnaireBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 答卷端认证实现。
 *
 * <p>数据来自两边，边界必须清楚：
 * <ul>
 *   <li><b>本服务</b>（auth 拥有）：答卷者 {@code exam_user}、角色 {@code exam_role}、
 *       角色×问卷映射 {@code exam_role_questionnaire}</li>
 *   <li><b>question 服务</b>（通过 {@link QuestionClient}）：问卷本身
 *       {@code questionnaire.name / status / sort_no}</li>
 * </ul>
 * 所以「这套卷是否已发布」只能问 question，本地查不到 —— 这也是为什么
 * 登录页和登录校验都必须先调一次 Feign。
 *
 * <p>两条链路对「题库服务挂了」的处理完全不同，是刻意的：
 * 登录页拿不到清单 → 报"服务暂不可用"（总比显示"暂无问卷"让人以为没配好）；
 * 档案回显拿不到问卷名 → 降级成 null（会话本身是有效的，不该因为显示不出一个标题就踢人）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamAuthServiceImpl implements ExamAuthService {

    /** exam_user.status / exam_role.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** questionnaire.status：1 已发布 */
    private static final Integer QUIZ_PUBLISHED = 1;

    /** BCrypt 密文的固定特征：$2a$ / $2b$ / $2y$ 开头，全长 60 */
    private static final int BCRYPT_LENGTH = 60;

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper roleQuizMapper;
    private final QuestionClient questionClient;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    // ------------------------------------------------------------------
    // 登录页两级下拉
    // ------------------------------------------------------------------

    @Override
    public List<ExamQuestionnaireGroupVO> groups() {
        // ① 启用的角色，顺序由 exam_role.sort_no 决定。
        //    不用问卷的 sort_no 排一级：那个字段是「这套卷在本组里排第几」，
        //    一旦有人拿它当全局排序用，一级菜单的顺序会跟着问卷乱跳。
        List<ExamRole> roles = examRoleMapper.selectList(
                new LambdaQueryWrapper<ExamRole>()
                        .eq(ExamRole::getStatus, STATUS_ENABLED)
                        .orderByAsc(ExamRole::getSortNo)
                        .orderByAsc(ExamRole::getId));
        if (roles.isEmpty()) {
            return List.of();
        }

        // ② 角色挂了哪些问卷。只取两列：角色 7 行、映射十几行，
        //    这个量不值得写一条 JOIN SQL，但也没必要 SELECT *。
        List<ExamRoleQuestionnaire> links = roleQuizMapper.selectList(
                new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                        .select(ExamRoleQuestionnaire::getRoleId,
                                ExamRoleQuestionnaire::getQuestionnaireId));
        if (links.isEmpty()) {
            return List.of();
        }

        Map<Integer, Set<Integer>> quizIdsByRole = new HashMap<>();
        for (ExamRoleQuestionnaire link : links) {
            quizIdsByRole.computeIfAbsent(link.getRoleId(), k -> new HashSet<>())
                    .add(link.getQuestionnaireId());
        }

        // ③ 已发布的问卷。草稿和已归档的绝不能出现在学生眼前 ——
        //    后台录题录到一半学生就能选到，是最典型的上线事故。
        List<QuestionnaireBriefVO> published;
        try {
            published = questionClient.listPublished().orThrow();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("[答卷端] 拉取已发布问卷失败", e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库服务暂不可用，请稍后重试");
        }

        // ④ 组装。问卷清单为空的角色不出现 —— 一级选项点开是空的，比不显示更让人困惑。
        List<ExamQuestionnaireGroupVO> groups = new ArrayList<>();
        for (ExamRole role : roles) {
            Set<Integer> ids = quizIdsByRole.getOrDefault(role.getId(), Set.of());
            List<ExamQuestionnaireGroupVO.Item> children = published.stream()
                    .filter(q -> ids.contains(q.getId()))
                    // 二级 value 是 id 的字符串形式，前端原样回传，不做数字/字符串转换
                    .map(q -> new ExamQuestionnaireGroupVO.Item(String.valueOf(q.getId()), q.getName()))
                    .collect(Collectors.toList());
            if (!children.isEmpty()) {
                groups.add(new ExamQuestionnaireGroupVO(role.getCode(), role.getName(), children));
            }
        }
        return groups;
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

        // 问卷是否存在且已发布。下线后登录页还开着的学生（页面停了半小时才点登录）
        // 会走到这里 —— 提示「刷新重试」而不是「不存在」，对他而言确实只是过期了。
        QuestionnaireBriefVO quiz;
        try {
            List<QuestionnaireBriefVO> rows = questionClient
                    .listByIds(List.of(request.getQuestionnaireId())).orThrow();
            quiz = rows.isEmpty() ? null : rows.get(0);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("[答卷端登录] 查询问卷失败 questionnaireId={}", request.getQuestionnaireId(), e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库服务暂不可用，请稍后重试");
        }
        if (quiz == null || !QUIZ_PUBLISHED.equals(quiz.getStatus())) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选问卷不存在或已下线，请刷新页面后重试");
        }

        // ★ 唯一的身份闸：这套卷在不在你这个角色的清单里。
        //   没有它，改一下请求里的 questionnaireId 就能用学生账号把教师卷答掉，
        //   后台按角色统计的数据直接报废。学段已写进角色码（student_primary），
        //   小学学生这个角色根本挂不上初中卷，不需要再单独判学段。
        Long mapped = roleQuizMapper.selectCount(
                new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                        .eq(ExamRoleQuestionnaire::getRoleId, role.getId())
                        .eq(ExamRoleQuestionnaire::getQuestionnaireId, quiz.getId()));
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
                .questionnaireId(quiz.getId())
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
                person.getUsername(), role.getCode(), quiz.getId());

        return new ExamLoginVO(token, person.getId(), person.getUsername(), person.getRealName(),
                role.getCode(), role.getName(), quiz.getId(), quiz.getName(),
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

        // 问卷名、角色名现查，不从会话快照取：后台改了名字，学生刷新就该看到新名字。
        // 这里不要求 status=1 —— 登录之后问卷被下线，本次会话仍要能显示名字。
        // 题库服务不可用时降级为 null（前端显示「问卷 #id」），不阻断档案本身。
        String questionnaireName = null;
        if (current.getQuestionnaireId() != null) {
            try {
                List<QuestionnaireBriefVO> rows = questionClient
                        .listByIds(List.of(current.getQuestionnaireId())).orThrow();
                if (!rows.isEmpty()) {
                    questionnaireName = rows.get(0).getName();
                }
            } catch (Exception e) {
                log.warn("[答卷端档案] 问卷名查询失败 questionnaireId={}", current.getQuestionnaireId(), e);
            }
        }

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
