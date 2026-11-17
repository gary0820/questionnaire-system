package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.dto.SchoolIdImportRowRequestDTO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.RoleUserCountVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.auth.api.vo.UserSchoolIdVO;
import com.guizhou.survey.auth.api.dto.ExamUserImportRowDTO;
import com.guizhou.survey.auth.api.vo.ExamUserImportResultVO;
import java.util.List;

/**
 * 答卷者域的业务入口 —— 分三块，围绕的都是 {@code exam_user} 这同一个人：
 * <ol>
 *   <li><b>用户端</b>：答卷者自己登录、取档案、退出（原 {@code ExamAuthService}）；</li>
 *   <li><b>管理员端</b>：管理员维护名单（原 {@code ExamUserService} 的名单部分）；</li>
 *   <li><b>内部调用</b>：给 report 批量补人名（{@code /inner/user/brief}）。</li>
 * </ol>
 *
 * <p>三块合成一个接口：围绕的都是同一个人，方法挨在一起，
 * 「一个人能做什么、管理员能对他做什么」在一个文件里看得完整。
 *
 * <p>与后台认证（{@link AdminAuthService}）<b>仍是两套</b>，没有合并 —— 那是
 * {@code sys_user} 的事，校验规则也不同：后台只验账号密码，答卷端还要验
 * 「这套卷在不在你角色的清单里」。两者共用一套 JWT + Redis 会话，
 * 靠 {@code LoginUser.role = examinee} 区分。
 */
public interface ExamUserService {

    // ==================================================================
    //  一、用户端：答卷者自己的操作
    // ==================================================================

    /**
     * 登录：账号 + 密码，成功后签发 token 并写 Redis 会话。
     *
     * <p>登录只负责验明身份，不选卷 —— 选卷是登录后单独的一步
     * （{@link #listMyQuestionnaires()} + {@link #selectQuestionnaire(String, Integer)}），
     * 会话里 questionnaireId 此时为 null。
     */
    ExamLoginVO login(ExamLoginRequestDTO request);

    /**
     * 列出「我这一角色能答的问卷」—— 登录后「选择问卷」页的数据源。
     *
     * <p>角色从会话里取，前端不用也不能传 —— 传了就能看别的角色挂了哪些卷。
     *
     * <p>只给问卷 id 与角色信息，<b>不给问卷名</b>：{@code questionnaire} 表在
     * {@code survey_question} 库，属 question 服务，auth 的数据源连不到它。
     * 问卷名由前端从 question 服务的接口拿；在那之前前端降级显示「问卷 #id」。
     *
     * @return 该角色可答的问卷列表；没有映射时返回空列表
     */
    List<ExamRoleQuestionnaireVO.Item> listMyQuestionnaires();

    /** Rebuild a role list from current database records; return false for a disabled/missing role. */
    boolean syncRoleQuestionnaires(Integer roleId);

    /**
     * 选定本次要答的问卷 —— 「选择问卷」页点「开始答题」时调。
     *
     * <p>这一步是<b>身份闸</b>：这套卷在不在你这个角色的清单里。
     * 少了它，改一下请求里的 questionnaireId 就能用学生账号把教师卷答掉。
     *
     * <p>选定的 id 写回 Redis 会话（{@code LoginUser.questionnaireId}），
     * 之后的答题、交卷都以它为准。
     *
     * @param token        当前会话的 token（写回 Redis 要用）
     * @param questionnaireId 选中的问卷 id
     * @return 选定的问卷 id（回显用，前端可拿它跳转）
     */
    Integer selectQuestionnaire(String token, Integer questionnaireId);

    /** 取当前答卷者档案（刷新页面后靠它恢复身份），从网关注入的身份头还原 */
    ExamProfileVO profile();

    /** 登出：吊销 Redis 会话。幂等 —— token 为空或已过期都算成功 */
    void logout(String token);

    // ==================================================================
    //  二、管理员端：管理员维护答卷者名单
    // ==================================================================

    /**
     * 提交登录快照全量同步任务。
     *
     * <p>接口立即返回任务信息，实际扫描和 Redis 写入在后台线程执行；已有任务运行时返回原任务。
     * 同步之后登录只打一次 {@code HGET}，不再 {@code selectOne(username)} + {@code selectById(roleId)}。
     *
     * @return 异步任务进度快照
     */
    LoginSyncTaskVO startLoginSnapshotSync();

    /** 查询登录快照同步任务进度。 */
    LoginSyncTaskVO getLoginSnapshotSyncTask(String taskId);

    /**
     * 分页查询名单。
     * <p>五个筛选全是可选的：传了才拼，没传不限。
     * @param dto 分页参数 + 筛选条件
     * @return 总条数 + 当前页（含角色中文名，⛔ 不含密码）
     */
    ExamUserPageVO page(ExamUserPageDTO dto);

    /** 按答卷角色统计当前账号数据范围内的名单人数。 */
    List<RoleUserCountVO> countByRole();

    /**
     * 新增一个答卷者。
     * @param dto 档案 + 角色 + 初始密码（可空，空则默认 123456）
     * @return 新建记录的主键 id
     */
    Long create(ExamUserSaveDTO dto);

    /**
     * 编辑一个答卷者。<b>账号不可改。</b>
     *
     * <p>只改资料：姓名 / 角色 / 学校 / 市 / 区县 / 年级。
     * 密码与状态各有自己的通道（重置密码、启停接口），这里一律不碰 ——
     * 尤其不能碰密码：密码只能走专门的重置接口，避免编辑资料时误覆盖。
     *
     * <p>空白字段会<b>真的写成空</b>，不是"忽略"：编辑是显式修改，
     * 管理员把姓名删空就是要清空它。
     * <p>角色变化会吊销该答卷者的旧会话，避免会话里的角色快照继续生效。
     *
     * @param id  答卷者 id
     * @param dto 资料（username / password 字段被忽略）
     */
    void update(Long id, ExamUserSaveDTO dto);

    /**
     * 启用 / 停用（软删）。停用后该账号不能登录，已提交的答卷全部保留。
     * @param id     答卷者 id
     * @param status 1 启用 / 0 停用
     */
    void updateStatus(Long id, Integer status);

    /**
     * 重置密码（管理员操作，<b>不需要旧密码</b>）。
     *
     * <p>明文入库，与新增、导入时保持一致。
     * 监测场景是统一发号，管理员手上没有考生的旧密码，也不该有。
     *
     * <p>改密码后会扫描并吊销该答卷者的现有会话，避免旧 token 在过期前继续使用。
     *
     * @param id          答卷者 id
     * @param rawPassword 新密码明文（长度由 DTO 的 Bean Validation 卡住）
     */
    void resetPassword(Long id, String rawPassword);

    // ==================================================================
    //  三、内部调用：不对外暴露，只服务其它服务
    //
    //  这两个方法是配套的，且顺序不能反：
    //    ① listIdsByCondition —— 姓名/地区筛出"有哪些人"（只给 id，不带档案）
    //    ② listBriefByIds     —— 拿这批 id 换成人名/学校/地区（只给摘要，不再筛人）
    //  分开是为了让筛选走索引、让摘要在调用方真正需要时才查：
    //  report 先按条件筛出几百人，再只对这几百人取摘要，不必全表捞一遍档案。
    // ==================================================================

    /**
     * 按姓名/地区/问卷筛出答卷者 id 列表。
     * <p>问卷、姓名、市、区县、学校至少填一个（全空抛 {@code BIZ_ERROR}）。
     * <p>传了 {@code questionnaireId} 时是「该卷应签名单」，只出 status=1 且角色挂到这套卷的人，
     * 批量调用应传 afterId + limit 做键集分页。
     * @param dto 问卷 / 姓名 / 市 / 区县 / 学校及可选游标
     * @return 命中的答卷者 id，按 id 升序；一个都没命中返回空列表
     */
    List<Long> listIdsByCondition(ExamUserIdQueryDTO dto);

    /**
     * 按市/州统计某套卷的应签人数 —— report「各市州提交进度」的分母。
     *
     * <p>口径与 {@link #listIdsByCondition} 传 questionnaireId 时完全一致
     * （status=1 且角色挂到这套卷），只是这条<b>在库里就分好组</b>：
     * 几万个应签人只返回几十行，不用把 id 拉回来再逐个查地区。
     *
     * @param questionnaireId 问卷 id
     * @return 每个市/州一行，按 city 升序（city 可能为 null，表示未填写地区）；
     *         该卷没有任何应签人时返回空列表
     */
    List<CityUserCountVO> countByCity(Integer questionnaireId);

    /**
     * 按市/州 + 区县统计应签人数 —— 「市州明细」展开各区县时的分母。
     *
     * <p>口径与 {@link #countByCity} 一致，同一市州的区县之和等于该市州汇总值。
     */
    List<CityCountyCountVO> countByCounty(Integer questionnaireId);

    /**
     * 按 id 批量取档案摘要 —— 给 report 把 answer 行补成人名/学校用。
     * <p>只出六个字段（见 {@link UserBriefVO}），连 SQL 都不查 password 列。
     * <p>空集合 / 含 null / 重复 id 都由本方法消化，调用方不用洗数据；
     * 查不到的 id 直接不出现在结果里。
     * @param ids 答卷者 id 集合，允许为 null
     * @return 命中的档案摘要，按 id 升序（可能比入参少，不会多）
     */
    List<UserBriefVO> listBriefByIds(List<Long> ids);

    /**
     * 按用户 id 集合聚合市州、区县人数，最多 50000 个 id。
     */
    List<UserRegionCountVO> countRegionsByIds(List<Long> ids);

    /**
     * 批量导入名单（一次请求 = 一批，前端按 ≤2000 行切好再发）。
     *
     * <p>三种结局分开计数：新建 / 覆盖 / 跳过（skipExisting）+ 失败明细。
     * 逐行独立，一行失败不影响其它行 —— 不整批回滚。
     *
     * @param rows         一批待导入的行
     * @param skipExisting true 时已存在的账号直接跳过（只给"断点续传重试"用，
     *                     防止上一批"服务端已提交但响应丢了"时把数据又覆盖一遍）
     */
    ExamUserImportResultVO importUsers(List<ExamUserImportRowDTO> rows, boolean skipExisting);

    /** 按账号批量补录原始学校编码。 */
    ExamUserImportResultVO importSchoolIds(List<SchoolIdImportRowRequestDTO> rows);

    /** 按授权范围批量读取导出需要的原始学校编码。 */
    List<UserSchoolIdVO> schoolIds(List<Long> userIds);

}
