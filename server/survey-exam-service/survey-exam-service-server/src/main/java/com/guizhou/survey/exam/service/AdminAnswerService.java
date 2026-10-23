package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;

/**
 * 管理端已提交答题记录查询。
 */
public interface AdminAnswerService {

    /**
     * 校验管理员身份后分页查询，每次提交独立展示，不按答卷者或问卷去重。
     *
     * @param query 已在接口入口校验的分页参数与可选筛选条件
     * @return 总条数与当前页基础信息，无数据时 rows 为空列表
     */
    AnswerPageVO page(AnswerPageRequestDTO query);
}
