package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.client.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.service.ExamAuthService;
import com.guizhou.survey.auth.client.vo.ExamLoginVO;
import com.guizhou.survey.auth.client.vo.ExamProfileVO;
import com.guizhou.survey.auth.client.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.client.QuestionClient;
import com.guizhou.survey.question.client.dto.QuestionnaireDTO;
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
 * <p>身份模型：{@code exam_user.role_id → exam_role} 是角色，
 * 「这个角色能答哪些卷」由 {@code exam_role_questionnaire} 表达 —— 这两张表归本服务。
 *
 * <p><b>微服务化的关键改动</b>：questionnaire 表归题库服务，这里不再有 QuestionnaireMapper。
 * 「问卷存不存在、是不是已发布」一律问 {@link QuestionClient}，
 * 角色×问卷映射仍查本地表（它记录的是"角色能答什么"，属于身份域）。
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
    private final QuestionClient questionClient;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    // ------------------------------------------------------------------
    // 登录页选项
    // ------------------------------------------------------------------

    @Override
    public List<ExamQuestionnaireGroupVO> groups() {
        // ① 启用的角色，先后顺序由 exam_role.sort_no 决定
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

        // ③ 已发布问卷由题库服务给出（草稿和已归档绝不能出现在学生眼前）。
        //    这一步以前是本地查 questionnaire 表，现在是跨服务调用 —— 数据所有权变了，逻辑没变。
        List<QuestionnaireDTO> published = questionClient.listPublished().orThrow();

        Map<Integer, QuestionnaireDTO> publishedById = new LinkedHashMap<>();
        for (QuestionnaireDTO q : published) {
            publishedById.put(q.getId(), q);
        }

        // ④ 组装。角色的问卷清单为空就不出现 —— 一级选项点开是空的，比不显示更让人困惑。
        List<ExamQuestionnaireGroupVO> groups = new ArrayList<>();
        for (ExamRole role : roles) {
            Set<Integer> ids = quizIdsByRole.getOrDefault(role.getId(), Set.of());
            List<ExamQuestionnaireGroupVO.Item> children = publishedById.values().stream()
                    .filter(q -> ids.contains(q.getId()))
                    // 二级选项的 value 是 id 的字符串形式，前端原样回传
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

        // 账号不存在和密码错误给同一句提示 —— 一旦区分开，攻击者就能拿它当探测器
        if (person == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        verifyPassword(person, request.getPassword());

        if (person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系学校");
        }

        // 角色禁用要在这里拦，而不是只在登录页藏掉选项
        ExamRole role = findEnabledRole(person.getRoleId());
        if (role == null) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号还没有配置角色，请联系管理员");
        }

        QuestionnaireDTO quiz = questionClient.findById(request.getQuestionnaireId()).orThrow();
        if (quiz == null || quiz.getStatus() == null || quiz.getStatus() != 1) {
            // 问卷下线了但登录页还开着（学生页面停了半小时才点登录）就会走到这里。
            throw new BizException(ResultCode.BIZ_ERROR, "所选问卷不存在或已下线，请刷新页面后重试");
        }

        // ★ 唯一的身份闸：这套卷在不在你角色的清单里。
        //   没有它，改一下请求里的 questionnaireId 就能用学生账号把教师卷答掉。
        Long mapped = roleQuizMapper.selectCount(new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                .eq(ExamRoleQuestionnaire::getRoleId, role.getId())
                .eq(ExamRoleQuestionnaire::getQuestionnaireId, quiz.getId()));
        if (mapped == 0) {
            throw new BizException(ResultCode.FORBIDDEN, "你的身份不能填写这套问卷，请重新选择");
        }

        String token = jwtUtils.generate(person.getId(), person.getUsername(), Roles.EXAMINEE);

        LoginUser session = LoginUser.builder()
                .userId(person.getId())
                .username(person.getUsername())
                .realName(person.getRealName())
                .role(Roles.EXAMINEE)
                .roleCode(role.getCode())
                // 存的是「这次选了哪套」—— 一个角色可以有多套卷，人可以在登录页挑
                .questionnaireId(quiz.getId())
                .build();

        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[答卷端登录] 会话序列化失败, userId={}", session.getUserId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }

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
        if (person == null || person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        // 问卷名、角色名都现查，不从会话快照取：后台改了名字，学生刷新页面就该看到新名字。
        // 这里不要求 status=1 —— 登录之后问卷被下线，本次会话仍要能把名字显示出来。
        QuestionnaireDTO quiz = current.getQuestionnaireId() == null
                ? null
                : questionClient.findById(current.getQuestionnaireId()).orThrow();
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
     * <p>库里的 password 列可能是两种形态：
     * <ul>
     *   <li><b>明文</b>（批量导入时的统一初始密码 123456）：直接字符串比对，
     *       比对成功后<b>立刻加密写回库</b>，这个人下次登录起走的就是 BCrypt 分支。</li>
     *   <li><b>BCrypt 密文</b>（{@code $2a$...}，60 字符）：走 {@code matches}。</li>
     * </ul>
     *
     * <p>为什么不全量预加密：27 万名单 × 100ms ≈ 7 小时，导入阶段跑不完。
     */
    private void verifyPassword(ExamUser person, String rawPassword) {
        String stored = person.getPassword();

        // 库里没密码（历史数据 / 导入时漏了）一律拒绝。
        // 宁可让人去找管理员重置，也不能因为「这列是空的」就放行 —— 那等于把账号裸奔。
        if (!StringUtils.hasText(stored)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        // BCrypt 密文的固定特征：$2a$ / $2b$ / $2y$ 开头，全长 60 字符
        if (stored.length() == 60 && stored.startsWith("$2")) {
            if (!ENCODER.matches(rawPassword, stored)) {
                throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
            }
            return;
        }

        // 走到这里说明还是明文初始密码
        if (!stored.equals(rawPassword)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号或密码错误");
        }

        // 明文比对通过，立刻就地升级成 BCrypt 密文。
        // 只 new 一个带 id 和 password 的壳去 updateById —— MyBatis-Plus 默认只更新非 null 字段。
        try {
            ExamUser patch = new ExamUser();
            patch.setId(person.getId());
            patch.setPassword(ENCODER.encode(rawPassword));
            examUserMapper.updateById(patch);
        } catch (Exception e) {
            // 升级失败不该影响本次登录 —— 密码本身是对的，大不了下次再走一遍明文比对
            log.warn("[答卷端登录] 密码升级为 BCrypt 失败, userId={}", person.getId(), e);
        }
    }

    /**
     * 取启用状态的角色。
     *
     * <p>停用/不存在的角色一律返回 null，由调用方决定怎么提示 ——
     * 登录时是「不能登录」，me 时是「角色名查不到」。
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
}
