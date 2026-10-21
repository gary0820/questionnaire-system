package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamUser;

/**
 * 答卷者表的数据库入口。
 *
 * <p>不加 @Mapper 注解 —— 启动类上有 @MapperScan("com.guizhou.survey.mapper")，
 * 这个包下所有接口会被统一注册，一个个加注解是重复劳动。
 */
public interface ExamUserMapper extends BaseMapper<ExamUser> {
}
