package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.client.dto.ExamUserDTO;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部接口：给 exam / report 服务取答卷者档案。
 *
 * <p>不经过网关（网关没为 /inner/** 配路由），只接受带内部凭据的调用，
 * 凭据校验在 {@code InnerAuthInterceptor}。
 *
 * <p>返回的 DTO 不含 password —— 实体不外泄这条规矩，跨服务调用同样适用。
 */
@RestController
@RequestMapping("/inner/users")
@RequiredArgsConstructor
public class ExamUserInnerController {

    private final ExamUserMapper examUserMapper;

    @GetMapping("/{id}")
    public Result<ExamUserDTO> find(@PathVariable("id") Long id) {
        ExamUser user = examUserMapper.selectById(id);
        if (user == null) {
            return Result.ok(null);
        }
        return Result.ok(ExamUserDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .schoolName(user.getSchoolName())
                .city(user.getCity())
                .county(user.getCounty())
                .grade(user.getGrade())
                .roleId(user.getRoleId())
                .status(user.getStatus())
                .build());
    }
}
