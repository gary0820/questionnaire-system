package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.mapper.ScopedUserMapper;
import com.guizhou.survey.auth.mapper.model.SchoolScopeCount;
import com.guizhou.survey.auth.service.OrgScopeService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 辖区明细必须区分本卷对象、非本卷对象和未配置名单。 */
class InnerOrgControllerTest {

    @Test
    void schoolsExposeTargetStateForZeroExpectedRows() {
        OrgScopeService scopeService = mock(OrgScopeService.class);
        ScopedUserMapper mapper = mock(ScopedUserMapper.class);
        InnerOrgController controller = new InnerOrgController(scopeService, mapper);
        SchoolScopeVO target = school(1L, "目标学校", "S001");
        SchoolScopeVO notTarget = school(2L, "非目标学校", "S002");
        SchoolScopeVO noRoster = school(3L, "未配置学校", "S003");
        when(scopeService.schools()).thenReturn(List.of(target, notTarget, noRoster));
        when(mapper.countsByScopes(eq(9), any())).thenReturn(List.of(
                count("S001", 10L, 20L),
                count("S002", 0L, 5L)));

        var rows = controller.schools(9).getData();

        assertEquals(SchoolScopeVO.TARGET, rows.get(0).getTargetState());
        assertEquals(SchoolScopeVO.NOT_TARGET, rows.get(1).getTargetState());
        assertEquals(SchoolScopeVO.NO_ROSTER, rows.get(2).getTargetState());
        assertEquals(10L, rows.get(0).getExpected());
        assertEquals(0L, rows.get(1).getExpected());
    }

    private SchoolScopeVO school(Long orgId, String school, String schoolId) {
        return new SchoolScopeVO(orgId, "甲市", "甲县", school, null, null, schoolId);
    }

    private SchoolScopeCount count(String schoolId, Long count, Long activeCount) {
        SchoolScopeCount row = new SchoolScopeCount();
        row.setSchoolId(schoolId);
        row.setCity("甲市");
        row.setCounty("甲县");
        row.setSchool(schoolId);
        row.setCount(count);
        row.setActiveCount(activeCount);
        return row;
    }
}
