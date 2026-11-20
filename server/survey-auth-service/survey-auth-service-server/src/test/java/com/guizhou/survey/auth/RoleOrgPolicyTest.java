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
    @Test
    void cityAndCountyAdminsCanOnlyBindMatchingLevels() {
        SysRole cityRole = new SysRole();
        cityRole.setRoleKey("city_admin");
        SysRole countyRole = new SysRole();
        countyRole.setRoleKey("county_admin");

        SysOrg city = new SysOrg();
        city.setType("city");
        SysOrg county = new SysOrg();
        county.setType("county");
        SysOrg school = new SysOrg();
        school.setType("school");

        assertDoesNotThrow(() -> RoleOrgPolicy.requireCompatible(cityRole, city));
        assertDoesNotThrow(() -> RoleOrgPolicy.requireCompatible(countyRole, county));
        assertThrows(BizException.class, () -> RoleOrgPolicy.requireCompatible(cityRole, county));
        assertThrows(BizException.class, () -> RoleOrgPolicy.requireCompatible(countyRole, school));
    }
}
