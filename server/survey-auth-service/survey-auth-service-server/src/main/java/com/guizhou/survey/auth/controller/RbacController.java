package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.dto.SysMenuSaveRequestDTO;
import com.guizhou.survey.auth.api.dto.SysRoleSaveRequestDTO;
import com.guizhou.survey.auth.api.vo.AdminMenuVO;
import com.guizhou.survey.auth.api.vo.SysRoleVO;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class RbacController {
    private final RbacService rbacService;

    @GetMapping("/role/list")
    @RequirePermission(PermissionCodes.ROLE_VIEW)
    public Result<List<SysRoleVO>> roles() {
        return Result.ok(rbacService.listRoles());
    }

    @GetMapping("/role/enabled")
    @RequirePermission(PermissionCodes.USER_VIEW)
    public Result<List<SysRoleVO>> enabledRoles() {
        return Result.ok(rbacService.listEnabledRoles());
    }

    @PostMapping("/role")
    @RequirePermission(PermissionCodes.ROLE_ADD)
    public Result<Long> createRole(@Valid @RequestBody SysRoleSaveRequestDTO dto) {
        return Result.ok(rbacService.createRole(dto));
    }

    @PutMapping("/role/{id}")
    @RequirePermission(PermissionCodes.ROLE_EDIT)
    public Result<Void> updateRole(@PathVariable("id") Long id,
                                   @Valid @RequestBody SysRoleSaveRequestDTO dto) {
        rbacService.updateRole(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/role/{id}")
    @RequirePermission(PermissionCodes.ROLE_REMOVE)
    public Result<Void> deleteRole(@PathVariable("id") Long id) {
        rbacService.deleteRole(id);
        return Result.ok();
    }

    @GetMapping("/role/{id}/menus")
    @RequirePermission(PermissionCodes.ROLE_VIEW)
    public Result<List<String>> roleMenus(@PathVariable("id") Long id) {
        return Result.ok(rbacService.menuIds(id).stream().map(String::valueOf).toList());
    }

    @PutMapping("/role/{id}/menus")
    @RequirePermission(PermissionCodes.ROLE_ASSIGN)
    public Result<Void> saveRoleMenus(@PathVariable("id") Long id, @RequestBody List<Long> menuIds) {
        rbacService.saveMenus(id, menuIds);
        return Result.ok();
    }

    @GetMapping("/role/{id}/orgs")
    @RequirePermission(PermissionCodes.ROLE_VIEW)
    public Result<List<String>> roleOrgs(@PathVariable("id") Long id) {
        return Result.ok(rbacService.orgIds(id).stream().map(String::valueOf).toList());
    }

    @PutMapping("/role/{id}/orgs")
    @RequirePermission(PermissionCodes.ROLE_ASSIGN)
    public Result<Void> saveRoleOrgs(@PathVariable("id") Long id, @RequestBody List<Long> orgIds) {
        rbacService.saveOrgs(id, orgIds);
        return Result.ok();
    }

    @GetMapping("/menu/tree")
    public Result<List<AdminMenuVO>> menus() {
        return Result.ok(rbacService.allMenuTree());
    }

    @PostMapping("/menu")
    @RequirePermission(PermissionCodes.MENU_ADD)
    public Result<Long> createMenu(@Valid @RequestBody SysMenuSaveRequestDTO dto) {
        return Result.ok(rbacService.createMenu(dto));
    }

    @PutMapping("/menu/{id}")
    @RequirePermission(PermissionCodes.MENU_EDIT)
    public Result<Void> updateMenu(@PathVariable("id") Long id,
                                   @Valid @RequestBody SysMenuSaveRequestDTO dto) {
        rbacService.updateMenu(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/menu/{id}")
    @RequirePermission(PermissionCodes.MENU_REMOVE)
    public Result<Void> deleteMenu(@PathVariable("id") Long id) {
        rbacService.deleteMenu(id);
        return Result.ok();
    }
}
