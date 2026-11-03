package com.guizhou.survey.exam.mapper;

import com.guizhou.survey.exam.mapper.model.AnswerParticipantAggregate;
import com.guizhou.survey.exam.mapper.model.AnswerTrendPoint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 报表聚合查询；单表但需要数据库聚合，因此使用显式 XML。 */
@Mapper
public interface AnswerReportMapper {

    AnswerParticipantAggregate selectParticipants(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("userIds") List<Long> userIds);

    /** 全卷提交行数及首末提交时间，使用问卷+时间索引。 */
    AnswerParticipantAggregate selectQuestionnaireTimeSummary(
            @Param("questionnaireId") Integer questionnaireId);

    /** 全卷去重提交人数。 */
    long selectSubmittedPeople(@Param("questionnaireId") Integer questionnaireId);

    /** 全卷提交次数不少于两次的人数。 */
    long selectRepeatPeople(@Param("questionnaireId") Integer questionnaireId);

    List<Long> selectSubmittedUserIds(@Param("questionnaireId") Integer questionnaireId);

    List<Long> selectSubmittedUserIdsPage(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("afterId") Long afterId,
            @Param("limit") int limit);

    List<AnswerTrendPoint> selectTrendByHour(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    List<AnswerTrendPoint> selectTrendByDay(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
