package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 后台账号。
 *
 * <p>单表操作全部走 BaseMapper 的方法（selectOne / selectPage / insert / updateById），
 * 不在这里写 SQL。
 *
 * <p>⛔ 项目规约：Mapper 接口上禁止 {@code @Select} / {@code @Update} 这类注解 SQL。
 * 需要 JOIN 时手写 XML 放 {@code src/main/resources/mapper/}，
 * 原因不是洁癖 —— 注解里的 SQL 一长就没法格式化、没法复用片段、出错只能整段重看。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
