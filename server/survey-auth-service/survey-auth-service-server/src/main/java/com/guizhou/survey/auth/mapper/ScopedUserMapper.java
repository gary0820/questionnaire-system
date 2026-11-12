package com.guizhou.survey.auth.mapper;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import com.guizhou.survey.auth.mapper.model.SchoolScopeCount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 学校应答名单聚合，表均属于 auth。@author survey @since 2026-11-10 */
@Mapper
public interface ScopedUserMapper {
    /** 只查询该学校有效名单实际关联的问卷ID。 */
    List<Integer> questionnaireIds(@Param("scope") SchoolScopeVO scope);

    /** 全部机构范围：一次查出所有启用应填人员关联的问卷。 */
    List<Integer> allQuestionnaireIds();
    /** 一次统计全部授权学校的应填人数，避免逐校 N+1。 */
    List<SchoolScopeCount> countsByScopes(
            @Param("questionnaireId") Integer questionnaireId,
            @Param("scopes") List<SchoolScopeVO> scopes);
    /** 原用户有权限时才调用，SQL固定最多1000条，不返回个人资料。 */
    List<Long> ids(@Param("questionnaireId") Integer questionnaireId,
                   @Param("scope") SchoolScopeVO scope, @Param("afterId") Long afterId);

    /** 从答卷名单读取去重后的市州、区县、学校，供机构目录同步。 */
    List<ExamineeOrgRow> listOrganizationRows();
}
