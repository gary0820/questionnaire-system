package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.support.AdminOnly;
import com.guizhou.survey.auth.service.ExamRoleQuestionnaireService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 角色 × 问卷映射的读写。
 *
 * <p>读走 XML（{@code selectByRoleId} 要 JOIN exam_role 取角色 code/name）；
 * 写是单表增删，走 MyBatis-Plus —— 与项目规约一致（单表 MP、有 JOIN 写 XML）。
 */
@Service
@RequiredArgsConstructor
public class ExamRoleQuestionnaireServiceImpl implements ExamRoleQuestionnaireService {

    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper examRoleQuestionnaireMapper;

    @Override
    public List<ExamRoleQuestionnaireVO.Item> listByRole(Integer roleId) {
        requireRole(roleId);
        return examRoleQuestionnaireMapper.selectByRoleId(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(Integer roleId, List<Integer> questionnaireIds) {
        AdminOnly.check();
        requireRole(roleId);

        // 1. 先删干净。全量替换语义：勾选框就是「这个角色能答哪些卷」的完整快照
        examRoleQuestionnaireMapper.delete(new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                .eq(ExamRoleQuestionnaire::getRoleId, roleId));

        // 2. 再按新列表插入。空集合表示「一套都不挂」，到此为止
        if (questionnaireIds == null || questionnaireIds.isEmpty()) {
            return;
        }

        // 去重 + 去 null：前端勾选正常不会重复，但接口是对外契约，重复值会让
        // 「角色 × 问卷」多出一行 —— 而 /inner/user/ids 那边是把这张表 JOIN 进
        // 应签名单的，重复映射会让同一人算两次（那里已加 DISTINCT 兜底，
        // 但根上不该写重复数据）
        for (Integer questionnaireId : questionnaireIds.stream().filter(Objects::nonNull).distinct().toList()) {
            ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
            mapping.setRoleId(roleId);
            mapping.setQuestionnaireId(questionnaireId);
            examRoleQuestionnaireMapper.insert(mapping);
        }

        // 不校验 questionnaireIds 里的问卷是否真实存在：
        // questionnaire 表在 survey_question 库（question 服务），auth 连不到它，
        // 也没有可调的 /inner 校验接口。前端传的是从 question 列表里选出来的 id，
        // 脏 id 的后果是「该卷在选卷页显示但打不开」，由 question 侧兜底。
    }

    /**
     * 角色必须存在。
     *
     * <p>{@code exam_role_questionnaire.role_id} 没有物理外键，写一个不存在的 roleId
     * 也能插进去，之后永远查不出来（JOIN 不上任何角色）—— 这种脏数据只能靠人肉清理。
     * 所以在入口挡一道。
     */
    private void requireRole(Integer roleId) {
        if (roleId == null || examRoleMapper.selectById(roleId) == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色不存在，请刷新页面重试");
        }
    }
}
