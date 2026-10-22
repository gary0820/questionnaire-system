package com.guizhou.survey.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.exam.entity.Answer;
import org.apache.ibatis.annotations.Mapper;

/**
 * 答题数据。纯 INSERT 追加（仅 Consumer 消费落库一条写入路径；一人一卷可多次提交、每次一行，取最新）。
 */
@Mapper
public interface AnswerMapper extends BaseMapper<Answer> {
}
