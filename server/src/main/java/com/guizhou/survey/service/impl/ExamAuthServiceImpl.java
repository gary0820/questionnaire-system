package com.guizhou.survey.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import com.guizhou.survey.common.ResultCode;
import com.guizhou.survey.common.Roles;
import com.guizhou.survey.common.UserContext;
import com.guizhou.survey.dto.ExamLoginRequestDTO;
import com.guizhou.survey.entity.ExamRole;
import com.guizhou.survey.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.entity.ExamUser;
import com.guizhou.survey.entity.Questionnaire;
import com.guizhou.survey.mapper.ExamRoleMapper;
import com.guizhou.survey.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.mapper.ExamUserMapper;
import com.guizhou.survey.mapper.QuestionnaireMapper;
import com.guizhou.survey.service.ExamAuthService;
import com.guizhou.survey.vo.ExamLoginVO;
import com.guizhou.survey.vo.ExamProfileVO;
import com.guizhou.survey.vo.ExamQuestionnaireGroupVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 答卷端认证（学生 / 教师 / 校长 / 学校账号）。
 *
 * <p>2026-10-20 结构升级：身份从 {@code exam_user.audience} 一个字符串，
 * 换成 {@code exam_user.role_id → exam_role} 的角色对象，
 * 「这个角色能答哪些卷」由 {@code exam_role_questionnaire} 表达。
 *
 * <p>三条链路因此都变简单了：
 * <ol>
 *   <li>登录页选项：直接读 exam_role，显示名就在 {@code exam_role.name} 里。</li>
 *   <li>登录校验：只剩一句「这套卷在不在你这个角色的清单里」，学段是角色的固有属性。</li>
 *   <li>{@code exam_user.quiz_code} 删除：「该答哪套卷」不再是人的属性 ——
 *       小学教师一个人要答 4 套，一列根本存不下。</li>
 * </ol>
 *
 * <p><b>2026-10-20 晚（采纳师兄版结构 + 答卷端加密码）</b>，四件事变了：
 * <ol>
 *   <li>问卷从「按 code 查」改成「按 id 查」——{@code questionnaire.code} 列已被删除，
 *       连带 {@code uk_code_ver} 的多版本去重逻辑一起删掉了。</li>
 *   <li>登录多了一道<b>密码校验</b>，采用<b>懒加密</b>：库里存明文初始密码（123456），
 *       用户第一次登对之后立刻 BCrypt 加密写回，之后比对的就是密文。
 *       为什么不全量预加密：27 万名单 × 100ms 要 7 小时，导入阶段跑不完。</li>
 *   <li>{@code exam_user.login_account} 列名改回 {@code username}。</li>
 *   <li>「这套卷挂在这个角色上」由 JOIN questionnaire 比 code 改成单表比 id，
 *       少一次 JOIN；代价写在 {@code ExamRoleQuestionnaireMapper} 的注释里。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamAuthServiceImpl implements ExamAuthService {

    /**
     * BCrypt 编码器是无状态的，可以全局复用一个实例。
     *
     * <p>和后台账号 {@code AuthServiceImpl} 用的是同一套算法，但各自持有一个实例 ——
     * 将来后台想调强度（stretch）不会把答卷端 27 万账号的比对一起变慢。
     */
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper roleQuizMapper;
    private final QuestionnaireMapper questionnaireMapper;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    // ------------------------------------------------------------------
    // 登录页选项
    // ------------------------------------------------------------------

    @Override
    public List<ExamQuestionnaireGroupVO> groups() {
        // ① 启用的角色，先后顺序由 exam_role.sort_no 决定。
        //    为什么不用 questionnaire.sort_no 排序：那个字段是「这套卷在本组里排第几」，
        //    一旦有人拿它当全局排序用，一级菜单的顺序就会跟着问卷乱跳。
        List<ExamRole> roles = examRoleMapper.selectList(
                new LambdaQueryWrapper<ExamRole>()
                        .eq(ExamRole::getStatus, 1)
                        .orderByAsc(ExamRole::getSortNo)
                        .orderByAsc(ExamRole::getId));
        if (roles.isEmpty()) {
            return List.of();
        }

        // ② 角色挂了哪些问卷。全表扫：角色 7 行、映射 14 行，这个量不值得再写一条 JOIN SQL。
        List<ExamRoleQuestionnaire> links = roleQuizMapper.selectList(null);
        if (links.isEmpty()) {
            return List.of();
        }

        Map<Integer, Set<Integer>> quizIdsByRole = new HashMap<>();
        for (ExamRoleQuestionnaire link : links) {
            quizIdsByRole.computeIfAbsent(link.getRoleId(), k -> new HashSet<>())
                    .add(link.getQuestionnaireId());
        }

        // ③ 已发布（status=1）的问卷。草稿和已归档的绝不能出现在学生眼前 ——
        //    后台录题录到一半学生就能选到，是最典型的上线事故。
        //    ⚠️ 这里不再有「同 code 多版本取最新」那套逻辑：code/version 列都没了，
        //       一套卷在库里只有一行，本来就只有一个版本。
        List<Questionnaire> published = questionnaireMapper.selectList(
                new LambdaQueryWrapper<Questionnaire>()
                        .eq(Questionnaire::getStatus, 1)
                        .orderByAsc(Questionnaire::getSortNo)
                        .orderByAsc(Questionnaire::getId));

        Map<Integer, Questionnaire> publishedById = new LinkedHashMap<>();
        for (Questionnaire q : published) {
            publishedById.put(q.getId(), q);
        }

        // ④ 组装。角色的问卷清单为空就不出现 —— 一级选项点开是空的，比不显示更让人困惑。
        List<ExamQuestionnaireGroupVO> groups = new ArrayList<>();
        for (ExamRole role : roles) {
            Set<Integer> ids = quizIdsByRole.getOrDefault(role.getId(), Set.of());
            List<ExamQuestionnaireGroupVO.Item> children = publishedById.values().stream()
                    .filter(q -> ids.contains(q.getId()))
                    // 二级选项的 value 是 id 的字符串形式，前端原样回传，不做数字/字符串转换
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

        ExamUser person = examUserMapper.selectOne(new LambdaQueryWrapper<ExamUser>()
                .eq(ExamUser::getUsername, username));

        // 账号不存在和密码错误给同一句提示 —— 一旦区分开，攻击者就能拿它当探测器，
        // 批量判断哪些学号是真实的（27 万名单里摸出有效账号的成本会低得多）。
        if (person == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        verifyPassword(person, request.getPassword());

        if (person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系学校");
        }

        // 角色禁用要在这里拦，而不是只在登录页藏掉选项：
        // 登录页是用户刷新之前的快照，禁用之后仍然停在页面上的学生照样会点提交。
        ExamRole role = findEnabledRole(person.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
        }

        Questionnaire quiz = findPublishedById(request.getQuestionnaireId());
        if (quiz == null) {
            // 问卷下线了但登录页还开着（学生页面停了半小时才点登录）就会走到这里。
            // 提示「刷新重试」而不是「问卷不存在」，因为对它来说确实只是过期了。
            throw new BizException(ResultCode.BIZ_ERROR, "所选问卷不存在或已下线，请刷新页面后重试");
        }

        // ★ 唯一的身份闸：这套卷在不在你角色的清单里。
        //   没有它，改一下请求里的 questionnaireId 就能用学生账号把教师卷答掉，
        //   后台按角色统计出来的数据直接报废。
        //   注意这条校验同时覆盖了身份和学段 —— 学段写在角色码里（student_primary），
        //   小学学生这个角色根本挂不上初中卷，不需要再单独判学段。
        if (roleQuizMapper.countRoleQuizById(role.getId(), quiz.getId()) <= 0) {
            throw new BizException(ResultCode.FORBIDDEN, "你的身份不能填写这套问卷，请重新选择");
        }

        String token = jwtUtils.generate(person.getId(), person.getUsername(), Roles.EXAMINEE);

        LoginUser session = LoginUser.builder()
                .userId(person.getId())
                // LoginUser.username 是两端共用的会话字段（后台那边存 sys_user.username），
                // 这里塞的是答卷者的登录账号，语义都是「这次登录用的账号」。
                .username(person.getUsername())
                .realName(person.getRealName())
                .role(Roles.EXAMINEE)
                .roleCode(role.getCode())
                // 存的是「这次选了哪套」—— 一个角色可以有多套卷，人可以在登录页挑
                .questionnaireId(quiz.getId())
                .build();

        writeSession(token, session);

        return new ExamLoginVO(token, person.getId(), person.getUsername(), person.getRealName(),
                role.getCode(), role.getName(), quiz.getId(), quiz.getName(),
                person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 刷新恢复身份
    // ------------------------------------------------------------------

    @Override
    public ExamProfileVO me() {
        LoginUser current = UserContext.require();

        // ⚠️ 这个判断一个字都不能省。
        // LoginUser.userId 对答卷者是 exam_user.id，对后台账号是 sys_user.id ——
        // 两张表的主键会重号。不先看 role 就拿去 selectById，
        // 管理员（或任何非答卷 token）打这个接口，会拿到同 id 的那个学生的档案。
        if (!Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "当前登录不是答卷账号");
        }

        ExamUser person = examUserMapper.selectById(current.getUserId());

        // 会话还在、名单里的人却被删了或停用了：按登录失效处理，让前端重新登录。
        // 这里刻意不返回一个「空档案」—— 前端拿到空壳会以为还登录着，
        // 然后卡在一张没有题目的页面上，比直接踢回登录页难查得多。
        if (person == null || person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        // 问卷名、角色名都从表里现查，不从会话快照取：
        // 后台改了名字，学生刷新页面就该看到新名字。
        // 这里不要求 status=1 —— 登录之后问卷被下线，本次会话仍要能把名字显示出来。
        Questionnaire quiz = findById(current.getQuestionnaireId());
        ExamRole role = findEnabledRole(person.getRoleId());

        return new ExamProfileVO(person.getId(), person.getUsername(), person.getRealName(),
                // roleCode 用会话里的快照：它是登录那一刻定下的身份，不该因后台改角色而漂移；
                // roleName 现查，角色被停用/删除时给 null，前端降级只显示 code
                current.getRoleCode(),
                role == null ? null : role.getName(),
                current.getQuestionnaireId(),
                quiz == null ? null : quiz.getName(),
                person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    /**
     * 校验密码 —— ⭐ 懒加密的实现就在这里。
     *
     * <p>库里的 password 列可能是两种形态，靠 {@link #isBcryptHash} 区分：
     * <ul>
     *   <li><b>明文</b>（批量导入时的统一初始密码 123456）：直接字符串比对，
     *       比对成功后<b>立刻加密写回库</b>，这个人下次登录起走的就是 BCrypt 分支。</li>
     *   <li><b>BCrypt 密文</b>（{@code $2a$...}，60 字符）：走 {@code matches}。</li>
     * </ul>
     *
     * <p>为什么不「第一次登录时强制改密码」：27 万中小学生集中答题，
     * 强制改密会制造大量"忘了自己改的是什么"的工单，得不偿失。
     * 加密写回对用户完全透明，他仍然用 123456 登录，只是库里不再是明文。
     */
    private void verifyPassword(ExamUser person, String rawPassword) {
        String stored = person.getPassword();

        // 库里没密码（历史数据 / 导入时漏了）一律拒绝。
        // 宁可让人去找管理员重置，也不能因为「这列是空的」就放行 —— 那等于把账号裸奔。
        if (!StringUtils.hasText(stored)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        if (isBcryptHash(stored)) {
            if (!ENCODER.matches(rawPassword, stored)) {
                throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
            }
            return;
        }

        // 走到这里说明还是明文初始密码
        if (!stored.equals(rawPassword)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }
        upgradeToBcrypt(person.getId(), rawPassword);
    }

    /**
     * 把明文密码就地升级成 BCrypt 密文。
     *
     * <p>只 new 一个带 id 和 password 的壳去 updateById —— MyBatis-Plus 默认只更新非 null 字段，
     * 所以<b>不会误伤</b> real_name / role_id 等其他列。
     * {@code createTime / updateTime} 上标了 {@code updateStrategy = NEVER}，也不会被拼进 UPDATE。
     */
    private void upgradeToBcrypt(Long userId, String rawPassword) {
        try {
            ExamUser patch = new ExamUser();
            patch.setId(userId);
            patch.setPassword(ENCODER.encode(rawPassword));
            examUserMapper.updateById(patch);
        } catch (Exception e) {
            // 升级失败不该影响本次登录 —— 密码本身是对的，
            // 大不了下次登录再走一遍明文比对。这里只记日志，不往上抛。
            log.warn("[答卷端登录] 密码升级为 BCrypt 失败, userId={}", userId, e);
        }
    }

    /** BCrypt 密文的固定特征：$2a$ / $2b$ / $2y$ 开头，全长 60 字符 */
    private static boolean isBcryptHash(String s) {
        return s.length() == 60 && s.startsWith("$2");
    }

    private void writeSession(String token, LoginUser session) {
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[答卷端登录] 会话序列化失败, userId={}", session.getUserId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }
    }

    /**
     * 取启用状态的角色。
     *
     * <p>停用/不存在的角色一律返回 null，由调用方决定怎么提示 ——
     * 登录时是「不能登录」，me 时是「角色名查不到」。别在这里抛异常，
     * 因为这两个场景需要的处理完全不同。
     */
    private ExamRole findEnabledRole(Integer roleId) {
        if (roleId == null) {
            return null;
        }
        ExamRole role = examRoleMapper.selectById(roleId);
        if (role == null || role.getStatus() == null || role.getStatus() != 1) {
            return null;
        }
        return role;
    }

    /** 登录用：必须存在且已发布 */
    private Questionnaire findPublishedById(Integer id) {
        Questionnaire quiz = findById(id);
        boolean published = quiz != null && quiz.getStatus() != null && quiz.getStatus() == 1;
        return published ? quiz : null;
    }

    /** 按主键查问卷，不判状态（me 接口要能显示已下线问卷的名字） */
    private Questionnaire findById(Integer id) {
        return id == null ? null : questionnaireMapper.selectById(id);
    }
}
