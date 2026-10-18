package com.guizhou.survey.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.entity.Roster;

/**
 * 名单查询。
 *
 * <p>接口和实现在阶段 1.4 只做一件事：把"数据范围过滤"接到真实的 SQL 上。
 * 名单管理的增删改、批量导入在阶段 4 再补。
 */
public interface RosterService {

    /**
     * 分页查询名单。
     *
     * @param pageNo 页码，从 1 开始
     * @param size   每页条数
     * @param city   前端传的筛选条件（只在管理员/省级账号下才生效）
     * @param county 同上
     */
    Page<Roster> page(long pageNo, long size, String city, String county);
}
