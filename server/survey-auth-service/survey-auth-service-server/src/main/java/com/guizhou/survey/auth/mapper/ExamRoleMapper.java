package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamRole;

/**
 * 角色字典的数据库入口。
 *
 * <p>不加 @Mapper —— 启动类上 @MapperScan("com.guizhou.survey.mapper") 统一注册。
 */
public interface ExamRoleMapper extends BaseMapper<ExamRole> {
}
