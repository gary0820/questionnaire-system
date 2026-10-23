package com.guizhou.survey.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.model.AnswerSubmitCountRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 答题数据。纯 INSERT 追加（仅 Consumer 消费落库一条写入路径；一人一卷可多次提交、每次一行，取最新）。
 */
@Mapper
public interface AnswerMapper extends BaseMapper<Answer> {

    /**
     * 批量计算指定答卷是同一用户对同一问卷的第几次提交。
     * create_time 相同时以自增 id 作为稳定的先后顺序。
     */
    @Select("""
            <script>
            SELECT current_answer.id AS answer_id,
                   COUNT(previous_answer.id) AS submit_count
            FROM answer current_answer
            JOIN answer previous_answer
              ON previous_answer.user_id = current_answer.user_id
             AND previous_answer.questionnaire_id = current_answer.questionnaire_id
             AND (
                    previous_answer.create_time &lt; current_answer.create_time
                 OR (previous_answer.create_time = current_answer.create_time
                     AND previous_answer.id &lt;= current_answer.id)
                 OR (previous_answer.create_time IS NULL
                     AND current_answer.create_time IS NOT NULL)
                 OR (previous_answer.create_time IS NULL
                     AND current_answer.create_time IS NULL
                     AND previous_answer.id &lt;= current_answer.id)
             )
            WHERE current_answer.id IN
            <foreach collection="answerIds" item="answerId" open="(" separator="," close=")">
                #{answerId}
            </foreach>
            GROUP BY current_answer.id
            </script>
            """)
    @Results({
            @Result(column = "answer_id", property = "answerId"),
            @Result(column = "submit_count", property = "submitCount")
    })
    List<AnswerSubmitCountRow> selectSubmitCounts(@Param("answerIds") List<Long> answerIds);
}
