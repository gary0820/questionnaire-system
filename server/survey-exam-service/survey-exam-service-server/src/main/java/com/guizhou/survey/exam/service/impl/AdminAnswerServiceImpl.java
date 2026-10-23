package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AdminAnswerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 单表数据库分页；显式选择基础字段，避免读取和返回整卷答案 JSON。
 */
@Service
@RequiredArgsConstructor
public class AdminAnswerServiceImpl implements AdminAnswerService {

    private final AnswerMapper answerMapper;

    @Override
    public AnswerPageVO page(AnswerPageRequestDTO query) {
        // 网关允许答卷者进入 /api/exam/**，管理端查询必须在访问数据库前再校验角色。
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可查询答题记录");
        }

        LambdaQueryWrapper<Answer> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId, Answer::getCreateTime)
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId())
                .eq(query.getQuestionnaireId() != null, Answer::getQuestionnaireId, query.getQuestionnaireId())
                .orderByDesc(Answer::getCreateTime, Answer::getId);

        Page<Answer> page = answerMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        List<AnswerPageVO.Item> rows = page.getRecords().stream()
                .map(answer -> new AnswerPageVO.Item(
                        answer.getId(), answer.getUserId(), answer.getQuestionnaireId(), answer.getCreateTime()))
                .toList();
        return new AnswerPageVO(page.getTotal(), rows);
    }
}
