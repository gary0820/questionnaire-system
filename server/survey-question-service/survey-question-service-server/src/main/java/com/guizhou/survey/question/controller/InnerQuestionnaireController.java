package com.guizhou.survey.question.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.api.vo.QuestionnaireBriefVO;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

/**
 * 问卷摘要的内部接口 —— 服务间调用专用。
 *
 * <p>路径在 {@code /inner/**} 下，由 survey-common 的 {@code InnerAuthInterceptor}
 * 校验 {@code X-Internal-Token}；网关也没有为 /inner/** 配路由，
 * 外部请求从公网进不来。
 *
 * <p>为什么 auth 不直接连库查 {@code questionnaire}：
 * 按「一表一主」，这张表只有本服务能写能读，
 * 否则「问卷已发布」这条规则的判断会散落在多个服务里，
 * 将来改状态机（比如加"审核中"）就得挨个改。
 */
@RestController
@RequestMapping("/inner/questionnaire")
@RequiredArgsConstructor
public class InnerQuestionnaireController {

    /** questionnaire.status 的已发布值。字典定义见 schema.sql 该列的注释 */
    private static final int STATUS_PUBLISHED = 1;

    private final QuestionnaireMapper questionnaireMapper;

    /**
     * 已发布的问卷清单，按 sort_no 升序。
     *
     * <p>调用方拿到后还要按角色过滤（哪些角色能答哪套卷是 auth 的事），
     * 这里只负责「哪些卷对外可见」。
     */
    @GetMapping("/published")
    public Result<List<QuestionnaireBriefVO>> listPublished() {
        List<Questionnaire> rows = questionnaireMapper.selectList(
                new LambdaQueryWrapper<Questionnaire>()
                        .eq(Questionnaire::getStatus, STATUS_PUBLISHED)
                        .orderByAsc(Questionnaire::getSortNo)
                        .orderByAsc(Questionnaire::getId));
        return Result.ok(rows.stream().map(InnerQuestionnaireController::toBrief).toList());
    }

    /**
     * 按 id 批量查，<b>不限制状态</b>。
     *
     * <p>为什么不限状态：已经登录的学生刷新页面时要显示问卷名，
     * 而那套卷可能刚好被后台下线了。这时如果只返回已发布的，
     * 学生的标题就会变成「问卷 #3」—— 看着像数据坏了。
     *
     * <p>空入参直接返回空列表：让它落到下面那条 {@code IN ()} 上，
     * MySQL 会直接报语法错，而不是"查不到"。
     */
    @PostMapping("/brief")
    public Result<List<QuestionnaireBriefVO>> listByIds(@RequestBody(required = false) List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Result.ok(List.of());
        }
        // 去重 + 去 null：调用方可能把前端传来的空字符串转成 null 再塞进来
        List<Integer> distinctIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Result.ok(List.of());
        }
        List<Questionnaire> rows = questionnaireMapper.selectList(
                new LambdaQueryWrapper<Questionnaire>()
                        .in(Questionnaire::getId, distinctIds)
                        .orderByAsc(Questionnaire::getSortNo)
                        .orderByAsc(Questionnaire::getId));
        return Result.ok(rows.stream().map(InnerQuestionnaireController::toBrief).toList());
    }

    private static QuestionnaireBriefVO toBrief(Questionnaire q) {
        return new QuestionnaireBriefVO(q.getId(), q.getName(), q.getStatus(), q.getSortNo());
    }
}
