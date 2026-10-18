package com.guizhou.survey.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.common.DataScopeHelper;
import com.guizhou.survey.entity.Roster;
import com.guizhou.survey.mapper.RosterMapper;
import com.guizhou.survey.service.RosterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class RosterServiceImpl implements RosterService {

    private final RosterMapper rosterMapper;

    @Override
    public Page<Roster> page(long pageNo, long size, String city, String county) {
        long safePage = Math.max(pageNo, 1);
        long safeSize = Math.min(Math.max(size, 1), 100);

        LambdaQueryWrapper<Roster> w = new LambdaQueryWrapper<>();

        // ① 前端传的筛选条件：只有"不受范围限制"的账号（管理员 / 省级）才允许用它收窄。
        //    市级账号传 city=遵义市？直接忽略 —— 他的范围已经锁死在会话里了。
        boolean canNarrow = DataScopeHelper.isUnrestricted();
        w.eq(canNarrow && StringUtils.hasText(city), Roster::getCity, city);
        w.eq(canNarrow && StringUtils.hasText(county), Roster::getCounty, county);

        // ② 真正的锁：范围值只从会话取，前端说什么都不算
        DataScopeHelper.apply(w, Roster::getCity, Roster::getCounty, Roster::getSchoolCode);

        // ③ 排序字段写死，不给前端传 sortBy 的机会（拼进 SQL 就是注入面）
        w.orderByAsc(Roster::getId);

        Page<Roster> result = rosterMapper.selectPage(new Page<>(safePage, safeSize), w);
        log.debug("[名单查询] page={} size={} 前端city={} 前端county={} 命中={} 条",
                safePage, safeSize, city, county, result.getTotal());
        return result;
    }
}
