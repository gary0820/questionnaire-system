package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;

import java.util.List;

/**
 * 角色 × 问卷映射（{@code exam_role_questionnaire}）的业务入口 —— 后台「角色管理」页的勾选区。
 *
 * <p>与答卷端那条链路的区别：答卷端走 {@code /api/exam/my-questionnaires}
 * （角色从会话取，只读，在 {@link ExamUserService} 里）；这里是管理员维护，
 * 传入 roleId、可写。
 *
 * <p><b>写入是「全量替换」语义</b>：前端把勾选后的完整 id 列表发上来，
 * 后端先删掉该角色的全部映射再按新列表插入。
 * 不是增量 diff —— 勾选框本来就是「这个角色能答哪些卷」的完整快照，
 * 做成增量反而要前端算增删两组，多一层出错的空间。
 */
public interface ExamRoleQuestionnaireService {

    /**
     * 某个角色挂了哪些卷（按角色 sortNo、问卷 id 排序）。
     *
     * @param roleId 角色 id，不存在时抛 {@code BizException}
     * @return 映射列表；该角色一套卷都没挂时返回空列表
     */
    List<ExamRoleQuestionnaireVO.Item> listByRole(Integer roleId);

    /**
     * 全量替换某角色的问卷分配。
     *
     * <p>一次事务内「删旧 + 插新」：中途失败要整批回滚，
     * 否则会出现「旧的全删了、新的没插进去」——该角色下的人登录后一套卷都看不到。
     *
     * @param roleId           角色 id，不存在时抛 {@code BizException}
     * @param questionnaireIds 勾选后的完整问卷 id 列表；传空集合表示「一套都不挂」
     */
    void save(Integer roleId, List<Integer> questionnaireIds);
}
