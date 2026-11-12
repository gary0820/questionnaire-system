package com.guizhou.survey.exam.support;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 管理端答卷统计的数据范围。
 *
 * <p>返回 {@code null} 表示全部机构，不追加学校条件；返回空列表表示当前账号
 * 没有学校范围，调用方必须按零结果处理，不能退化成全省查询。
 *
 * @author survey
 * @since 2026-11-12
 */
@Component
@RequiredArgsConstructor
public class AnswerDataScopeService {
    private final AuthOrgClient authOrgClient;

    public List<SchoolScopeVO> scopedSchools() {
        LoginUser actor = UserContext.require();
        if (Boolean.TRUE.equals(actor.getSuperAdmin())) {
            return null;
        }
        DataScope dataScope = DataScope.fromCode(actor.getDataScope());
        if (dataScope == DataScope.ALL) {
            return null;
        }
        if (dataScope == null) {
            throw new BizException(ResultCode.FORBIDDEN, "账号数据范围无效，请重新登录");
        }
        List<SchoolScopeVO> scopes = authOrgClient.scopes().orThrow();
        return scopes == null ? List.of() : List.copyOf(scopes);
    }
}
