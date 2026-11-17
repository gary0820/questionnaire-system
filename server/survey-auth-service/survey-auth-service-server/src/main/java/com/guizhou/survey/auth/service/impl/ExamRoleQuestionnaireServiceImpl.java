package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.support.AdminOnly;
import com.guizhou.survey.auth.support.AuthHotDataVersion;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.ExamQuestionnaireSelectionCache;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.auth.support.RegionCountCache;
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
 * <p>角色资料由本服务先查一次，映射表本身只做单表增删查，统一走 MyBatis-Plus。
 */
@Service
@RequiredArgsConstructor
public class ExamRoleQuestionnaireServiceImpl implements ExamRoleQuestionnaireService {

    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper examRoleQuestionnaireMapper;
    private final RegionCountCache regionCountCache;
    private final ExamQuestionnaireSelectionCache questionnaireSelectionCache;
    private final AuthHotDataVersion hotDataVersion;
    private final AfterCommitExecutor afterCommitExecutor;

    @Override
    public List<ExamRoleQuestionnaireVO.Item> listByRole(Integer roleId) {
        ExamRole role = requireRole(roleId);
        return roleQuestionnaires(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(Integer roleId, List<Integer> questionnaireIds) {
        PermissionChecker.require(PermissionCodes.ANSWER_ROLE_ASSIGN);
        if (roleId == null || examRoleMapper.selectForUpdate(roleId) == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色不存在，请刷新页面重试");
        }

        // 1. 先删干净。全量替换语义：勾选框就是「这个角色能答哪些卷」的完整快照
        examRoleQuestionnaireMapper.delete(new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                .eq(ExamRoleQuestionnaire::getRoleId, roleId));

        // 2. 再按新列表插入。空集合表示「一套都不挂」，循环自然不执行。
        //    去重 + 去 null：前端勾选正常不会重复；数据库唯一索引
        //    uk_role_questionnaire 是并发场景下的最终防线。
        if (questionnaireIds != null) {
            for (Integer questionnaireId : questionnaireIds.stream().filter(Objects::nonNull).distinct().toList()) {
                ExamRoleQuestionnaire mapping = new ExamRoleQuestionnaire();
                mapping.setRoleId(roleId);
                mapping.setQuestionnaireId(questionnaireId);
                examRoleQuestionnaireMapper.insert(mapping);
            }
        }

        // 3. 挂卷一变，这些卷的应签人数立刻变了 —— 不清缓存，报表最多 5 分钟还显示旧的分母
        regionCountCache.evictAll();
        questionnaireSelectionCache.evictAfterCommit(roleId);
        afterCommitExecutor.execute(hotDataVersion::bumpScopedSummary);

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
    private ExamRole requireRole(Integer roleId) {
        ExamRole role = roleId == null ? null : examRoleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色不存在，请刷新页面重试");
        }
        return role;
    }

    private List<ExamRoleQuestionnaireVO.Item> roleQuestionnaires(ExamRole role) {
        return examRoleQuestionnaireMapper.selectList(
                        new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                                .eq(ExamRoleQuestionnaire::getRoleId, role.getId())
                                .orderByAsc(ExamRoleQuestionnaire::getQuestionnaireId))
                .stream()
                .map(mapping -> new ExamRoleQuestionnaireVO.Item(
                        role.getId(), mapping.getQuestionnaireId(),
                        role.getCode(), role.getName(), null))
                .toList();
    }
}
