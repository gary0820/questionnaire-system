package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.api.vo.AnswerPageVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedCountVO;
import com.guizhou.survey.exam.api.vo.UnsubmittedPageVO;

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

    /**
     * 校验管理员身份后分页查询某套问卷的未答卷人员（应答名单 − 已交过该卷的人）。
     *
     * @param query 已在接口入口校验的分页参数；问卷必填，市、区县、姓名、学校可选
     * @return 未答卷总人数与当前页人员
     */
    UnsubmittedPageVO pageUnsubmitted(UnsubmittedPageRequestDTO query);

    /**
     * 实时统计当前筛选条件下的全部未答卷组合。
     *
     * @param query 与分页接口相同的筛选条件
     * @return 精确总数及按问卷拆分的数量
     */
    UnsubmittedCountVO countUnsubmitted(UnsubmittedPageRequestDTO query);

    /**
     * 查看答卷详情：答卷者信息、问卷结构、作答内容。
     *
     * @param answerId 答卷 ID
     * @return 答卷详情
     */
    AnswerDetailVO getDetail(Long answerId);
}
