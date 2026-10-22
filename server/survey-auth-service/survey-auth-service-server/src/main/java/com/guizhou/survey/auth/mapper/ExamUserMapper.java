package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 答卷者。
 *
 * <p>后续「未提交名单」需要 LEFT JOIN answer 表 —— 但 answer 属于 exam 服务，
 * 跨服务不许写别人的表，那个查询要用 Feign 调 exam 的 {@code /inner/**} 拿已交名单，
 * 在内存里做差集（见组件设计文档里 report 的编排思路）。本 Mapper 保持单表。
 */
@Mapper
public interface ExamUserMapper extends BaseMapper<ExamUser> {
}
