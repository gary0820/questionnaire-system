package com.guizhou.survey.exam.mapper;

import com.guizhou.survey.exam.mapper.model.UnsubmittedAnswerRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 未答卷实时反连接查询。只读 survey_auth 名单 schema，不修改其数据。
 */
@Mapper
public interface UnsubmittedAnswerMapper {

    List<UnsubmittedAnswerRow> selectPage(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName,
            @Param("offset") long offset,
            @Param("limit") int limit);

    long selectCount(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("realName") String realName,
            @Param("city") String city,
            @Param("county") String county,
            @Param("schoolName") String schoolName);
}
