package com.guizhou.survey.exam.support;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 答卷统计范围只信任登录会话和 auth 的机构解析。 */
class AnswerDataScopeServiceTest {
    private final AuthOrgClient authOrgClient = mock(AuthOrgClient.class);
    private final AnswerDataScopeService service = new AnswerDataScopeService(authOrgClient);

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void allScopeDoesNotAddSchoolFilter() {
        UserContext.set(LoginUser.builder()
                .dataScope(DataScope.ALL.getCode())
                .superAdmin(false)
                .build());

        assertNull(service.scopedSchools());
        verify(authOrgClient, never()).scopes();
    }

    @Test
    void schoolScopeComesFromTrustedAuthContext() {
        SchoolScopeVO school = new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "第80中学", null);
        when(authOrgClient.scopes()).thenReturn(Result.ok(List.of(school)));
        UserContext.set(LoginUser.builder()
                .dataScope(DataScope.ORG_ONLY.getCode())
                .superAdmin(false)
                .build());

        assertEquals(List.of(school), service.scopedSchools());
    }

    @Test
    void invalidScopeFailsClosed() {
        UserContext.set(LoginUser.builder()
                .dataScope(null)
                .superAdmin(false)
                .build());

        assertThrows(BizException.class, service::scopedSchools);

        verify(authOrgClient, never()).scopes();
    }
}
