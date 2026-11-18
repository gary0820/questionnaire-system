package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.mapper.ScopedUserMapper;
import com.guizhou.survey.auth.mapper.model.SchoolScopeCount;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.common.api.*;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 必须同时具备内部凭据和原用户身份，不凭内部凭据升级成全省查询。@author survey @since 2026-11-10 */
@RestController
@Validated
@RequiredArgsConstructor
public class InnerOrgController {
    private final OrgScopeService scopeService;
    private final ScopedUserMapper mapper;

    /** 返回当前账号数据范围内的学校，供答卷统计按机构过滤。 */
    @GetMapping("/inner/org/scopes")
    public Result<List<SchoolScopeVO>> scopes() {
        return Result.ok(scopeService.schoolsForScope());
    }

    @GetMapping("/inner/org/schools")
    public Result<List<SchoolScopeVO>> schools(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        List<SchoolScopeVO> schools = scopeService.schools();
        if (!schools.isEmpty()) {
            Map<SchoolKey, SchoolScopeCount> counts = mapper.countsByScopes(questionnaireId, schools).stream()
                    .collect(Collectors.toMap(
                            row -> new SchoolKey(row.getCity(), row.getCounty(), row.getSchool()),
                            row -> row,
                            (left, right) -> {
                                left.setCount(left.getCount() + right.getCount());
                                left.setActiveCount(left.getActiveCount() + right.getActiveCount());
                                return left;
                            }));
            schools.forEach(school -> {
                SchoolScopeCount count = counts.get(
                        new SchoolKey(school.getCity(), school.getCounty(), school.getSchool()));
                long expected = count == null ? 0L : count.getCount();
                long active = count == null ? 0L : count.getActiveCount();
                school.setExpected(expected);
                school.setTargetState(expected > 0 ? SchoolScopeVO.TARGET
                        : active > 0 ? SchoolScopeVO.NOT_TARGET : SchoolScopeVO.NO_ROSTER);
            });
        }
        return Result.ok(schools);
    }

    @GetMapping("/inner/org/user-ids")
    public Result<List<Long>> ids(@RequestParam("questionnaireId") @Positive Integer questionnaireId,
            @RequestParam("schoolOrgId") @Positive Long schoolOrgId,
            @RequestParam("afterId") @PositiveOrZero Long afterId) {
        SchoolScopeVO school = scopeService.schools().stream().filter(item -> item.getOrgId().equals(schoolOrgId))
                .findFirst().orElseThrow(() -> new BizException(ResultCode.FORBIDDEN, "学校不在授权范围内"));
        return Result.ok(mapper.ids(questionnaireId, school, afterId));
    }

    private record SchoolKey(String city, String county, String school) {
    }
}
