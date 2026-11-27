package com.guizhou.survey.exam.mapper;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.exam.mapper.model.AnswerParticipantAggregate;
import com.guizhou.survey.exam.mapper.model.AnswerTrendPoint;
import com.guizhou.survey.exam.mapper.model.SchoolSubmissionCount;
import com.guizhou.survey.exam.mapper.model.ScopedUserAnswerStat;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 报表聚合查询，使用显式 XML。 */
@Mapper
public interface AnswerReportMapper {

    /** 仅聚合非空已授权用户批次；空集合在XML中固定匹配零行。 */
    List<AnswerTrendPoint> selectScopedTrend(@Param("questionnaireId") Integer questionnaireId,
            @Param("userIds") List<Long> userIds, @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to, @Param("bucket") String bucket);

    AnswerParticipantAggregate selectParticipants(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("userIds") List<Long> userIds);

    /** 直接按学校范围聚合答卷者，避免按用户批次跨服务循环。 */
    List<ScopedUserAnswerStat> selectScopedUserStats(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("scopes") List<SchoolScopeVO> scopes);

    /** 按授权学校汇总当前有效名单中的已提交人数。 */
    List<SchoolSubmissionCount> selectScopedSchoolSubmittedCounts(
            @Param("questionnaireId") Integer questionnaireId, @Param("schoolIds") List<String> schoolIds);

    /** 一次构建全量学校聚合快照：每个有效应签账号一行，未提交时 answer 聚合字段为空。 */
    List<ScopedUserAnswerStat> selectAllEligibleUserStats(
            @Param("questionnaireId") Integer questionnaireId);

    /** 一次扫描完成提交行数、去重人数、重复人数和首末提交时间。 */
    AnswerParticipantAggregate selectQuestionnaireAggregate(
            @Param("questionnaireId") Integer questionnaireId);

    /** 按地区统计当前有效名单中提交过该卷的去重人数。 */
    List<UserRegionCountVO> selectSubmittedRegionCounts(@Param("questionnaireId") Integer questionnaireId);

    List<AnswerTrendPoint> selectTrendByHour(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    List<AnswerTrendPoint> selectTrendByDay(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
