package com.guizhou.survey.auth.mapper;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** 学校应答名单聚合，表均属于 auth。@author survey @since 2026-11-10 */
@Mapper
public interface ScopedUserMapper {
    /** 只查询该学校有效名单实际关联的问卷ID。 */
    List<Integer> questionnaireIds(@Param("scope") SchoolScopeVO scope);
    /** 同时按有效名单、角色挂卷和精确学校过滤。 */
    long count(@Param("questionnaireId") Integer questionnaireId, @Param("scope") SchoolScopeVO scope);
    /** 原用户有权限时才调用，SQL固定最多1000条，不返回个人资料。 */
    List<Long> ids(@Param("questionnaireId") Integer questionnaireId,
                   @Param("scope") SchoolScopeVO scope, @Param("afterId") Long afterId);
}
