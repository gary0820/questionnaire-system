package com.guizhou.survey.exam.mapper;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.guizhou.survey.exam.mapper.model.UnsubmittedExportRow;

import java.util.List;

/**
 * 未答卷实时反连接查询。只读 survey_auth 名单 schema，不修改其数据。
 */
@Mapper
public interface UnsubmittedAnswerMapper {

    List<Integer> selectMappedQuestionnaireIds(@Param("scopes") List<SchoolScopeVO> scopes);

    List<Integer> selectRoleIds(@Param("questionnaireId") Integer questionnaireId);

    List<Long> selectPage(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("offset") long offset,
            @Param("limit") int limit);

    long selectCount(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName);

    List<Long> selectPageByRole(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("offset") long offset,
            @Param("limit") int limit);

    long countByRole(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName);

    List<Long> selectPageByRoleIdRange(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("fromInclusive") long fromInclusive,
            @Param("toExclusive") Long toExclusive,
            @Param("offset") long offset,
            @Param("limit") int limit);

    long countCandidatesByRole(
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes);

    Long selectCandidateIdAtOffset(
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("offset") long offset);

    long countByRoleIdRange(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("fromInclusive") long fromInclusive,
            @Param("toExclusive") Long toExclusive);

    List<UnsubmittedExportRow> selectExportRowsByRole(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("roleId") Integer roleId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("afterId") long afterId,
            @Param("limit") int limit);

    List<UnsubmittedExportRow> selectExportRows(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("scopes") List<SchoolScopeVO> scopes,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("afterId") long afterId,
            @Param("limit") int limit);
}
