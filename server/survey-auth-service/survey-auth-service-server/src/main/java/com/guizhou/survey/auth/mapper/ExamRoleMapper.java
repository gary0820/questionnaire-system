package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色字典。
 *
 * <p>登录页的一级选项就是 {@code status = 1} 按 sort_no 排出来的这份数据，
 * 前端不维护任何 code→中文 的映射表。
 */
@Mapper
public interface ExamRoleMapper extends BaseMapper<ExamRole> {
}
