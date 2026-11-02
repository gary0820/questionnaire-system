package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerStatQueryDTO;
import com.guizhou.survey.exam.api.dto.AnswerTrendQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerCityCountVO;
import com.guizhou.survey.exam.api.vo.AnswerCountyCountVO;
import com.guizhou.survey.exam.api.vo.AnswerParticipantsVO;
import com.guizhou.survey.exam.api.vo.AnswerTrendVO;

import java.util.List;

/** 报表服务使用的内部只读统计能力。 */
public interface AnswerReportService {

    AnswerParticipantsVO participants(AnswerStatQueryDTO query);

    List<AnswerCityCountVO> countByCity(Integer questionnaireId);

    List<AnswerTrendVO> trend(AnswerTrendQueryDTO query);

    List<AnswerCountyCountVO> countByCounty(Integer questionnaireId);
}
