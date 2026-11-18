package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.ExamRoleSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamRoleVO;

import java.util.List;

/**
 * 角色字典（{@code exam_role}）的业务入口 —— 后台「角色管理」页用。
 *
 * <p>与答卷端那条链路的区别：答卷端只关心「<b>我这个</b>角色挂了哪些卷」
 * （{@code /api/exam/my-questionnaires}，角色从会话取，在
 * {@link ExamUserService} 里）；这里关心的是「<b>系统里有哪些</b>角色」，
 * 给管理员看的，可写。
 *
 * <p>角色 × 问卷的映射（{@code exam_role_questionnaire}）另开
 * {@code ExamRoleQuestionnaireService} —— 那是另一张表，类名跟着表走。
 */
public interface ExamRoleService {

    /**
     * 全部角色（含停用），按 {@code sort_no} 升序、id 兜底。
     *
     * <p>不过滤 status：角色管理页要能看到停用的角色才能启用回来，
     * 名单页的角色下拉走独立 {@link #enabledOptions()}。
     *
     * @return 角色列表，库里没有数据时返回空列表（不返回 null）
     */
    List<ExamRoleVO> list();

    /** 下拉专用：只返回启用角色，按 sortNo、id 升序。 */
    List<ExamRoleVO> enabledOptions();

    /**
     * 新增角色。
     *
     * <p>{@code code} 必须全局唯一：{@code exam_role} 表上<b>没有</b>唯一索引
     * （DDL 只有主键），只能在这里挡。重复 code 的后果是「按 code 找角色」
     * 拿到不确定的一条 —— 登录校验和年级校验都会跟着错。
     *
     * @param dto 角色信息，code / name 必填
     * @return 新角色的 id
     */
    Integer create(ExamRoleSaveDTO dto);

    /**
     * 编辑角色（只能改 name / sortNo / status）。
     *
     * <p><b>code 不可修改</b>：它是判断学段的唯一依据，
     * 改了会让年级校验静默失效。传了与库里不同的 code 直接报错。
     *
     * @param id  角色 id
     * @param dto 角色信息；sortNo / status 传 null 表示不改
     */
    void update(Integer id, ExamRoleSaveDTO dto);

    /**
     * 删除没有名单在用的角色，并一并删除它的问卷分配。
     *
     * <p>角色下只要还有答卷者就拒绝删除，避免 {@code exam_user.role_id} 指向不存在的角色；
     * 删除不可恢复。
     *
     * @param id 角色 id
     */
    void delete(Integer id);
}
