package com.guizhou.survey.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.model.SubmittedExportRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 答题数据。纯 INSERT 追加（仅 Consumer 消费落库一条写入路径；一人一卷可多次提交、每次一行，取最新）。
 */
@Mapper
public interface AnswerMapper extends BaseMapper<Answer> {

    /** 从提交时间升序索引读取最早边界，单行定位，不扫描整表。 */
    @Select("""
            SELECT MIN(create_time)
            FROM answer FORCE INDEX(idx_create_time_id)
            """)
    LocalDateTime selectMinCreateTime();

    /** 从提交时间升序索引反向读取最晚边界，单行定位，不扫描整表。 */
    @Select("""
            SELECT MAX(create_time)
            FROM answer FORCE INDEX(idx_create_time_id)
            """)
    LocalDateTime selectMaxCreateTime();

    /**
     * 统计一个互不重叠的提交时间范围。
     *
     * <p>强制使用 (create_time,id) 覆盖索引，和同表总 COUNT(*) 相比不读取答案大字段；
     * 多个范围由服务层并行执行，最终求和仍然是实时精确总数。
     */
    @Select("""
            SELECT COUNT(*)
            FROM answer FORCE INDEX(idx_create_time_id)
            WHERE create_time >= #{from}
              AND create_time < #{to}
            """)
    long countByCreateTimeRange(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /**
     * 统计最后一个开放时间桶。
     *
     * <p>不设置未来上限，边界查询之后刚提交的新答卷仍会被计入本次结果。
     */
    @Select("""
            SELECT COUNT(*)
            FROM answer FORCE INDEX(idx_create_time_id)
            WHERE create_time >= #{from}
            """)
    long countByCreateTimeFrom(@Param("from") LocalDateTime from);

    /** 按答卷者资料筛选已答卷，直接在数据库内关联名单，不把用户 ID 拉回应用。 */
    long countByProfile(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes);

    /** 按答卷者资料和授权学校统计提交记录数，不做人数去重。 */
    long countRowsByProfile(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes);

    List<Long> selectIdsByProfileDescending(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("offset") long offset,
            @Param("limit") int limit);

    List<Long> selectIdsByProfileAscending(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("offset") long offset,
            @Param("limit") int limit);

    List<Integer> selectQuestionnaireIdsByProfile(
            @Param("userId") Long userId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes);

    long countByProfileBefore(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("cutoff") LocalDateTime cutoff);

    List<Answer> selectByProfileDescendingAfter(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("cutoff") LocalDateTime cutoff,
            @Param("afterTime") LocalDateTime afterTime,
            @Param("afterId") Long afterId,
            @Param("limit") int limit);

    /** 只取名单主键，交给服务层按小批次并行统计，避免一次 JOIN 做几十万次随机查找。 */
    List<Long> selectProfileUserIds(
            @Param("userId") Long userId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes);

    long countByUserIds(
            @Param("userIds") List<Long> userIds,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("cutoff") LocalDateTime cutoff);

    long countRowsByUserIds(
            @Param("userIds") List<Long> userIds,
            @Param("questionnaireId") Integer questionnaireId);

    long countLatestByQuestionnaire(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("cutoff") LocalDateTime cutoff);

    /** 已答卷列表只统计每人每卷最新一次。 */
    long countLatestRows(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId);

    List<Integer> selectSubmittedQuestionnaireIds();

    List<Long> selectLatestIdsDescending(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("offset") long offset,
            @Param("limit") int limit);

    List<Long> selectLatestIdsAscending(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("offset") long offset,
            @Param("limit") int limit);

    List<Long> selectLatestIdsByProfileDescending(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("offset") long offset,
            @Param("limit") int limit);

    List<Long> selectLatestIdsByProfileAscending(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("offset") long offset,
            @Param("limit") int limit);

    long countRowsByProfileBefore(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("cutoff") LocalDateTime cutoff);

    long countRowsByUserIdsBefore(
            @Param("userIds") List<Long> userIds,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("cutoff") LocalDateTime cutoff);

    long countByQuestionnaireBefore(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("cutoff") LocalDateTime cutoff);

    /**
     * 无姓名、学校、地区筛选时，先用答卷索引取整批数据，不在这里串行回表名单。
     * 名单资料由服务层按 1000 个用户一组并行读取，再按原答卷顺序组装。
     */
    List<Answer> selectExportAnswersAfter(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("cutoff") LocalDateTime cutoff,
            @Param("afterTime") LocalDateTime afterTime,
            @Param("afterId") Long afterId,
            @Param("limit") int limit);

    /** 包含重复提交时按原提交记录导出。 */
    List<Answer> selectAllExportAnswersAfter(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("cutoff") LocalDateTime cutoff,
            @Param("afterTime") LocalDateTime afterTime,
            @Param("afterId") Long afterId,
            @Param("limit") int limit);

    /** 批量读取导出所需的最小名单字段，使用主键范围查询，不调用 auth 服务。 */
    List<UserBriefVO> selectExportUsersByIds(@Param("userIds") List<Long> userIds);

    List<SubmittedExportRow> selectExportRowsAfter(
            @Param("userId") Long userId,
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("schoolName") String schoolName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("cutoff") LocalDateTime cutoff,
            @Param("afterTime") LocalDateTime afterTime,
            @Param("afterId") Long afterId,
            @Param("limit") int limit);
}
