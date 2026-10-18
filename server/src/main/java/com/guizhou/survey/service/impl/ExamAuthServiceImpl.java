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
import com.guizhou.survey.dto.ExamLoginRequest;
import com.guizhou.survey.entity.Questionnaire;
import com.guizhou.survey.entity.Roster;
import com.guizhou.survey.mapper.QuestionnaireMapper;
import com.guizhou.survey.mapper.RosterMapper;
import com.guizhou.survey.service.ExamAuthService;
import com.guizhou.survey.vo.ExamLoginVO;
import com.guizhou.survey.vo.ExamProfileVO;
import com.guizhou.survey.vo.ExamQuestionnaireGroupVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static java.util.Map.entry;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExamAuthServiceImpl implements ExamAuthService {

    private final RosterMapper rosterMapper;
    private final QuestionnaireMapper questionnaireMapper;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    // ------------------------------------------------------------------
    // 一级菜单的排序与命名
    // ------------------------------------------------------------------

    /**
     * 一级分组的先后顺序。
     *
     * <p>为什么不靠 questionnaire.sort_no：sort_no 是"这套问卷在本组里排第几"，
     * 一旦有人把它当全局排序用来调，一级菜单（小学生/初中生…）就会跟着乱跳。
     * 这里写死"身份的展示顺序"，数据只决定"哪些组存在"。
     */
    private static final List<String> AUDIENCE_ORDER = List.of("student", "teacher", "principal", "school");
    private static final List<String> STAGE_ORDER = List.of("primary", "junior", "all");

    /**
     * (身份|学段) → 一级菜单显示名。
     *
     * <p>这里只有"翻译"，没有"要不要出现" —— 某个组出不出得来，完全取决于
     * questionnaire 表里有没有满足该组合的已发布问卷。所以：
     * <ul>
     *   <li>后台加一套「小学心理问卷」→ 自动出现在「小学生」下面，无需改代码</li>
     *   <li>新增一种身份（如「家长」）→ 需要在这里补一行翻译</li>
     * </ul>
     * 这是唯一合理的边界：audience / stage 是机器码，中文名必须有人翻。
     * 真要做到"连中文名也不用改"，就得把标签冗余存进问卷表，
     * 那同组两套卷标签写得不一致时，界面上会裂成两个「小学生」，得不偿失。
     */
    private static final Map<String, String> GROUP_LABEL = Map.ofEntries(
            entry("student|primary", "小学生"),
            entry("student|junior", "初中生"),
            entry("student|all", "学生"),
            entry("teacher|primary", "小学老师"),
            entry("teacher|junior", "初中老师"),
            entry("teacher|all", "老师"),
            entry("principal|primary", "小学校长"),
            entry("principal|junior", "初中校长"),
            entry("principal|all", "校长"),
            entry("school|primary", "小学（学校账号）"),
            entry("school|junior", "初中（学校账号）"),
            entry("school|all", "学校")
    );

    // ------------------------------------------------------------------
    // 登录页选项
    // ------------------------------------------------------------------

    @Override
    public List<ExamQuestionnaireGroupVO> groups() {
        // 只取已发布（status=1）。草稿和已归档的绝不能出现在学生眼前 ——
        // 后台录题录到一半，学生就能在登录页选到，是最典型的"上线事故"。
        List<Questionnaire> published = questionnaireMapper.selectList(
                new LambdaQueryWrapper<Questionnaire>()
                        .eq(Questionnaire::getStatus, 1)
                        .orderByAsc(Questionnaire::getSortNo)
                        .orderByAsc(Questionnaire::getId));

        // audience + stage 当分组键。用 LinkedHashMap 只为稳定，真正的顺序下面 sort 决定。
        Map<String, List<Questionnaire>> buckets = new LinkedHashMap<>();
        for (Questionnaire q : published) {
            String audience = key(q.getAudience());
            if (audience.isEmpty()) {
                // 没填受众的问卷归不了组。跳过并留一条日志，后台补数据时能发现。
                log.warn("[登录页选项] 问卷 code={} 没有 audience，已跳过", q.getCode());
                continue;
            }
            buckets.computeIfAbsent(audience + "|" + key(q.getStage()), k -> new ArrayList<>()).add(q);
        }

        return buckets.entrySet().stream()
                .map(e -> {
                    int bar = e.getKey().indexOf('|');
                    String audience = e.getKey().substring(0, bar);
                    String stage = e.getKey().substring(bar + 1);
                    List<ExamQuestionnaireGroupVO.Item> children = e.getValue().stream()
                            .map(q -> new ExamQuestionnaireGroupVO.Item(q.getCode(), q.getName()))
                            .collect(Collectors.toList());
                    return new ExamQuestionnaireGroupVO(audience, stage,
                            groupLabel(audience, stage), e.getKey(), children);
                })
                .sorted(Comparator
                        .comparingInt((ExamQuestionnaireGroupVO g) -> rank(AUDIENCE_ORDER, g.getAudience()))
                        .thenComparingInt(g -> rank(STAGE_ORDER, g.getStage())))
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------------
    // 登录
    // ------------------------------------------------------------------

    @Override
    public ExamLoginVO login(ExamLoginRequest request) {
        String username = request.getUsername().trim();
        String quizCode = request.getQuizCode().trim();

        Roster person = rosterMapper.selectOne(new LambdaQueryWrapper<Roster>()
                .eq(Roster::getUsername, username));

        if (person == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "账号不存在，请检查后重试");
        }
        if (person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系学校");
        }

        Questionnaire quiz = findPublished(quizCode);
        if (quiz == null) {
            // 问卷下线了但登录页还开着（学生页面停了半小时才点登录）就会走到这里。
            // 提示"刷新重试"而不是"问卷不存在"，因为对它来说确实只是过期了。
            throw new BizException(ResultCode.BIZ_ERROR, "所选问卷不存在或已下线，请刷新页面后重试");
        }

        // ① 身份类型严格校验：学生账号不能登老师卷，反之亦然。
        //    这是"让人自己选问卷"这套设计的最后一道闸。没有它，改一下 quizCode
        //    就能用学生账号把老师卷答掉 —— 后台按受众统计出来的数据直接报废。
        if (!key(quiz.getAudience()).equals(key(person.getAudience()))) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号不能填写这类问卷，请重新选择");
        }

        // ② 学段校验：只有能从 grade 推断出学段时才拦。
        //    名单是批量导入的，grade 可能为空、也可能写成"九年级（1）班"。
        //    推断不出来就放行 —— 宁可少拦一次，也不能让名单里真有的人登不进来。
        //    （问卷 stage=all 表示不分学段，同样放行。）
        String personStage = stageOfGrade(person.getGrade());
        String quizStage = key(quiz.getStage());
        if (personStage != null && !quizStage.isEmpty()
                && !"all".equals(quizStage) && !personStage.equals(quizStage)) {
            throw new BizException(ResultCode.FORBIDDEN, "所选问卷与账号所在学段不符，请重新选择");
        }

        String token = jwtUtils.generate(person.getId(), person.getUsername(), Roles.EXAMINEE);

        LoginUser session = LoginUser.builder()
                .userId(person.getId())
                .username(person.getUsername())
                .realName(person.getRealName())
                .role(Roles.EXAMINEE)
                .audience(person.getAudience())
                // 存的是"这次选了哪套"，不是 roster.quiz_code —— 一个人可以有多套可答
                .quizCode(quiz.getCode())
                .build();

        writeSession(token, session);

        return new ExamLoginVO(token, person.getId(), person.getUsername(), person.getRealName(),
                person.getAudience(), quiz.getCode(), quiz.getName(),
                person.getSchoolCode(), person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 刷新恢复身份
    // ------------------------------------------------------------------

    @Override
    public ExamProfileVO me() {
        LoginUser current = UserContext.require();

        // ⚠️ 这个判断一个字都不能省。
        // LoginUser.userId 对答卷者是 roster.id，对后台账号是 sys_user.id ——
        // 两张表的主键会重号。不先看 role 就拿去 selectById，
        // 管理员（或任何非答卷 token）打这个接口，会拿到同 id 的那个学生的档案。
        if (!Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "当前登录不是答卷账号");
        }

        Roster person = rosterMapper.selectById(current.getUserId());

        // 会话还在、名单里的人却被删了或停用了：按登录失效处理，让前端重新登录。
        // 这里刻意不返回一个"空档案" —— 前端拿到空壳会以为还登录着，
        // 然后卡在一张没有题目的页面上，比直接踢回登录页难查得多。
        if (person == null || person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        // 问卷名从表里现查，不从会话快照取：后台改了问卷名，学生刷新就该看到新名字。
        Questionnaire quiz = findByCode(current.getQuizCode());

        return new ExamProfileVO(person.getId(), person.getUsername(), person.getRealName(),
                person.getAudience(), current.getQuizCode(),
                quiz == null ? null : quiz.getName(),
                person.getSchoolCode(), person.getSchoolName(), person.getGrade());
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    private void writeSession(String token, LoginUser session) {
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[答卷端登录] 会话序列化失败, rosterId={}", session.getUserId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }
    }

    /** 登录用：必须存在且已发布 */
    private Questionnaire findPublished(String code) {
        Questionnaire quiz = findByCode(code);
        boolean published = quiz != null && quiz.getStatus() != null && quiz.getStatus() == 1;
        return published ? quiz : null;
    }

    /**
     * 按编号查问卷。
     *
     * <p>uk_code_ver 是 (code, version) 唯一键，同一编号可能有多版本共存 ——
     * 所以不能 selectOne，取版本号最大的那条（问卷改了版，学生答的应该是最新版）。
     */
    private Questionnaire findByCode(String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        List<Questionnaire> list = questionnaireMapper.selectList(
                new LambdaQueryWrapper<Questionnaire>()
                        .eq(Questionnaire::getCode, code.trim())
                        .orderByDesc(Questionnaire::getVersion)
                        .last("LIMIT 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 从 roster.grade 猜学段，猜不出返回 null（调用方据此跳过校验）。
     *
     * <p>覆盖的写法：
     * <pre>
     *   "五年级" / "八年级"   → primary / junior（认汉字数字）
     *   "初一" / "初二"       → junior（先看"初"字，否则"初一年级"里的"一"会被当成一年级）
     *   "九年级（1）班"       → junior（取第一个命中的汉字数字）
     * </pre>
     * 认不出的（"1年级"、空的、乱写的）一律返回 null，不拦。
     */
    private static String stageOfGrade(String grade) {
        if (!StringUtils.hasText(grade)) {
            return null;
        }
        String g = grade.trim();
        // 高中不在义务教育监测范围，不推断，免得把"高一"错判成一年级
        if (g.contains("高")) {
            return null;
        }
        if (g.contains("初")) {
            return "junior";
        }
        for (int i = 0; i < g.length(); i++) {
            int n = "一二三四五六七八九".indexOf(g.charAt(i));
            if (n >= 0) {
                return n < 6 ? "primary" : "junior";
            }
        }
        return null;
    }

    private static String groupLabel(String audience, String stage) {
        String label = GROUP_LABEL.get(audience + "|" + stage);
        if (label != null) {
            return label;
        }
        // 没翻译的组合原样吐出来。故意不美化 —— 这种组合只可能来自后台把
        // audience/stage 配错了，显示原始码能让运维一眼定位是数据问题，
        // 而不是在界面上到处找"我明明加了问卷怎么没有入口"。
        return stage.isEmpty() ? audience : audience + " / " + stage;
    }

    private static int rank(List<String> order, String value) {
        int i = order.indexOf(value);
        return i < 0 ? Integer.MAX_VALUE : i;
    }

    /** 统一小写去空白，避免库里一个写 "Student"、一个写 "student" 就分成两组 */
    private static String key(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
