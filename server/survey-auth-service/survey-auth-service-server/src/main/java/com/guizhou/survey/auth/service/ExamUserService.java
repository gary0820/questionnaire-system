package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;

import java.util.List;

/**
 * 答卷者域的业务入口 —— 分三块，围绕的都是 {@code exam_user} 这同一个人：
 * <ol>
 *   <li><b>用户端</b>：答卷者自己登录、取档案、退出（原 {@code ExamAuthService}）；</li>
 *   <li><b>管理员端</b>：管理员维护名单（原 {@code ExamUserService} 的名单部分）；</li>
 *   <li><b>内部调用</b>：给 report 批量补人名（{@code /inner/user/brief}）。</li>
 * </ol>
 *
 * <p>为什么合并：原来拆成 {@code ExamAuthService} / {@code ExamUserService} 两个接口 +
 * 两个实现，名字高度相似，读一处逻辑要在四个文件之间跳；而且两个实现各自注入
 * {@code ExamUserMapper}、{@code ExamRoleMapper}，同一批表被两个类同时持有。
 * 合并后「一个人能做什么、管理员能对他做什么」在一个文件里看得完整。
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
     * 登录页两级下拉的数据源。<b>免登录</b>。
     *
     * @return 一级 = 启用的角色，二级 = 该角色挂了且已发布的问卷；没有可答问卷的角色不出现
     */
    List<ExamQuestionnaireGroupVO> groups();

    /** 登录：问卷 + 账号 + 密码，成功后签发 token 并写 Redis 会话 */
    ExamLoginVO login(ExamLoginRequestDTO request);

    /** 取当前答卷者档案（刷新页面后靠它恢复身份），从网关注入的身份头还原 */
    ExamProfileVO profile();

    /** 登出：吊销 Redis 会话。幂等 —— token 为空或已过期都算成功 */
    void logout(String token);

    // ==================================================================
    //  二、管理员端：管理员维护答卷者名单
    // ==================================================================

    /**
     * 分页查询名单。
     * <p>五个筛选全是可选的：传了才拼，没传不限。
     * @param dto 分页参数 + 筛选条件
     * @return 总条数 + 当前页（含角色中文名，⛔ 不含密码）
     */
    ExamUserPageVO page(ExamUserPageDTO dto);

    /**
     * 新增一个答卷者。
     * @param dto 档案 + 角色 + 初始密码（可空，空则默认 123456）
     * @return 新建记录的主键 id
     */
    Long create(ExamUserSaveDTO dto);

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
     * 按姓名/地区筛出答卷者 id 列表。
     * <p>三个条件至少填一个（全空抛 {@code BIZ_ERROR}）；姓名模糊、市/区县精确。
     * <p>命中条数有上限（见实现里的 {@code MAX_ID_LIST_SIZE}），超了抛错让人补条件 ——
     * 不带条件的全表 id 列表调用方也用不上。
     * @param dto 姓名 / 市 / 区县
     * @return 命中的答卷者 id，按 id 升序；一个都没命中返回空列表
     */
    List<Long> listIdsByCondition(ExamUserIdQueryDTO dto);

    /**
     * 按 id 批量取档案摘要 —— 给 report 把 answer 行补成人名/学校用。
     * <p>只出六个字段（见 {@link UserBriefVO}），连 SQL 都不查 password 列。
     * <p>空集合 / 含 null / 重复 id 都由本方法消化，调用方不用洗数据；
     * 查不到的 id 直接不出现在结果里。
     * @param ids 答卷者 id 集合，允许为 null
     * @return 命中的档案摘要，按 id 升序（可能比入参少，不会多）
     */
    List<UserBriefVO> listBriefByIds(List<Long> ids);

}
