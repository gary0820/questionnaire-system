package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.service.ExamUserService;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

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
 * <h3>⚠️ 2026-10-22：已摘除对 question 服务的全部调用</h3>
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
public class ExamUserServiceImpl implements ExamUserService {

    /** exam_user.status / exam_role.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** BCrypt 密文的固定特征：$2a$ / $2b$ / $2y$ 开头，全长 60 */
    private static final int BCRYPT_LENGTH = 60;

    /** 新增时的默认初始密码。明文入库，首次登录成功后由登录逻辑升级为 BCrypt */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 批量回显档案时单次 IN 的上限。几万 id 一次拼进去 SQL 文本过长、执行计划膨胀 */
    private static final int BRIEF_BATCH_SIZE = 1000;

    /**
     * 按姓名/地区筛 id 时单次返回的条数上限。
     *
     * <p>只传「市」一个条件就能命中大半个库 —— 这种结果调用方拿去也没法用
     * （浏览器渲染几千行、report 再拼成 IN 也超包）。所以超限直接报错，
     * 让人补一个更细的条件（区县 / 姓名），比悄悄截断前 5000 条要好：
     * 截断的结果看起来是"筛完了"，实际少了人，报表会因此算错。
     */
    private static final int MAX_ID_LIST_SIZE = 5000;

    /**
     * 名单页每页条数上限。
     *
     * <p>分页改成手写 SQL 之后，MP 那个 {@code pagination.setMaxLimit(500)} 就管不到这里了，
     * 这是唯一的闸：不封顶的话，传 {@code size=999999} 就能把整张表拉进内存。
     * 前端 ProTable 的可选项是 10/20/50/100，200 留了一倍余量。
     */
    private static final int MAX_PAGE_SIZE = 200;

    /** 没传 / 传了非法值时的默认每页条数，与前端 ProTable 的默认值一致 */
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper roleQuizMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    // ==================================================================================
    //  一、用户端：答卷者自己的操作
    // ==================================================================================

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

        // ⚠️ 这个判断一个字都不能省 —— 理由不是「两表会重号」，而是端隔离：
        // 答卷端和后台共用同一套 JWT + 同一个网关，只靠 token 里的 role 区分身份。
        // 管理员（或任何非答卷 token）打这个接口，不该拿到学生档案。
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
        // 1. 分页参数收口。分页插件已经不用了，page < 1、size 越界都不会有人替你纠正 ——
        //    尤其是 size，不封顶的话前端传个 999999 就能把整张表拉进内存。
        int pageNo = (dto.getPage() == null || dto.getPage() < 1) ? 1 : dto.getPage();
        int pageSize = (dto.getSize() == null || dto.getSize() < 1)
                ? DEFAULT_PAGE_SIZE
                : Math.min(dto.getSize(), MAX_PAGE_SIZE);
        long offset = (long) (pageNo - 1) * pageSize;

        // 2. 先数总数。总数为 0 就直接返回空页，省掉一次注定查不到数据的查询
        long total = examUserMapper.countWithRole(dto);
        List<ExamUserPageVO.Item> rows = total == 0
                ? List.of()
                : examUserMapper.selectPageWithRole(dto, offset, pageSize);

        ExamUserPageVO vo = new ExamUserPageVO();
        vo.setTotal(total);
        vo.setList(rows);
        return vo;
    }

    @Override
    public Long create(ExamUserSaveDTO dto) {
        // 1. 账号查重：exam_user 上没有唯一索引（8 张表只留主键），只能应用层挡
        Long same = examUserMapper.selectCount(new LambdaQueryWrapper<ExamUser>()
                .eq(ExamUser::getUsername, dto.getUsername()));
        if (same != null && same > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号已存在：" + dto.getUsername());
        }

        // 2. 角色必须存在：role_id 没有物理外键，写错也能插，但登录时会"该账号没有角色"
        if (examRoleMapper.selectById(dto.getRoleId()) == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选角色不存在，请刷新页面重试");
        }

        // 3. 落库。密码存明文（懒加密会处理），status 固定 1
        ExamUser user = new ExamUser();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD);
        user.setRealName(dto.getRealName());
        user.setSchoolName(dto.getSchoolName());
        user.setCity(dto.getCity());
        user.setCounty(dto.getCounty());
        user.setGrade(dto.getGrade());
        user.setRoleId(dto.getRoleId());
        user.setStatus(1);
        examUserMapper.insert(user);   // MP 会把自增 id 回填到 user.id
        return user.getId();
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
        // 1. 三个条件全空一律拒。不带条件的"筛选"等于全表 —— 那这个接口就没意义了，
        //    而且必然撞上下面那个上限
        boolean hasRealName = StringUtils.hasText(dto.getRealName());
        boolean hasCity = StringUtils.hasText(dto.getCity());
        boolean hasCounty = StringUtils.hasText(dto.getCounty());
        if (!hasRealName && !hasCity && !hasCounty) {
            throw new BizException(ResultCode.BIZ_ERROR, "请至少填写姓名、市、区县中的一个条件");
        }

        // 2. 姓名 like、市/区县 eq：
        //    姓名是手输的（可能只记得一半），市/区县是下拉选的固定值 —— 对固定值做模糊
        //    只会把「云岩」错配到「云岩区XX校」，筛出来的人不对，报表就跟着错。
        //    boolean 重载的 false = 这一条不拼，正好实现"没传就不限"。
        List<ExamUser> rows = examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                // 只取主键一列。要摘要请另调 /inner/user/brief，password 连查都不查
                .select(ExamUser::getId)
                .like(hasRealName, ExamUser::getRealName, dto.getRealName())
                .eq(hasCity, ExamUser::getCity, dto.getCity())
                .eq(hasCounty, ExamUser::getCounty, dto.getCounty())
                .orderByAsc(ExamUser::getId)
                // 多取一条，用来判断"是否超限"，省掉一次 count 查询。
                // 拼进去的是编译期 int 常量，不是入参，没有注入面
                .last("LIMIT " + (MAX_ID_LIST_SIZE + 1)));

        if (rows.size() > MAX_ID_LIST_SIZE) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "命中人数超过 " + MAX_ID_LIST_SIZE + "，请补充区县或姓名后再筛");
        }

        return rows.stream().map(ExamUser::getId).toList();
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

        List<UserBriefVO> result = new ArrayList<>(distinctIds.size());
        // 分批查：单批 1000 条时 SQL 文本只有几十 KB，MySQL 解析和主键定位都还很快；
        // 一次塞几万个会顶到 max_allowed_packet 边缘，且执行计划退化
        for (int from = 0; from < distinctIds.size(); from += BRIEF_BATCH_SIZE) {
            List<Long> batch = distinctIds.subList(
                    from, Math.min(from + BRIEF_BATCH_SIZE, distinctIds.size()));

            // 只 select 用到的 6 列 —— password 连查都不查，比"查了不放进 VO"更彻底
            examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                            .select(ExamUser::getId, ExamUser::getUsername, ExamUser::getRealName,
                                    ExamUser::getSchoolName, ExamUser::getCity, ExamUser::getCounty)
                            .in(ExamUser::getId, batch)
                            .orderByAsc(ExamUser::getId))
                    .forEach(u -> result.add(new UserBriefVO(
                            u.getId(), u.getUsername(), u.getRealName(),
                            u.getSchoolName(), u.getCity(), u.getCounty())));
        }

        // 入参顺序不可控、又是分批查的，排一次让返回结果可复现
        result.sort(Comparator.comparing(UserBriefVO::getId));
        return result;
    }
}
