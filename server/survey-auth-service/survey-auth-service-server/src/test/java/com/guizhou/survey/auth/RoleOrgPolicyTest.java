package com.guizhou.survey.auth;

import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.support.RoleOrgPolicy;
import com.guizhou.survey.common.api.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoleOrgPolicyTest {
    @Test
    void schoolAdminCanOnlyBindSchoolOrganization() {
        SysRole role = new SysRole();
        role.setRoleKey("school_admin");

        SysOrg school = new SysOrg();
        school.setType("school");
        SysOrg county = new SysOrg();
        county.setType("county");

        assertDoesNotThrow(() -> RoleOrgPolicy.requireCompatible(role, school));
        assertThrows(BizException.class, () -> RoleOrgPolicy.requireCompatible(role, county));
    }
}
