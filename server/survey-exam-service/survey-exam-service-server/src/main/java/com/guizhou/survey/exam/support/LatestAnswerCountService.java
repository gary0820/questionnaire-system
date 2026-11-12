package com.guizhou.survey.exam.support;

import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** 已答卷列表总数：按问卷并行执行覆盖索引 COUNT(DISTINCT user_id)。 */
@Component
public class LatestAnswerCountService {
    private final AnswerMapper answerMapper;
    private final TaskExecutor latestAnswerCountExecutor;

    public LatestAnswerCountService(
            AnswerMapper answerMapper,
            @Qualifier("latestAnswerCountExecutor") TaskExecutor latestAnswerCountExecutor) {
        this.answerMapper = answerMapper;
        this.latestAnswerCountExecutor = latestAnswerCountExecutor;
    }

    public long count(Long userId, Integer questionnaireId) {
        if (questionnaireId != null || userId != null) {
            return answerMapper.countLatestRows(userId, questionnaireId);
        }
        List<Integer> questionnaireIds = answerMapper.selectSubmittedQuestionnaireIds();
        if (questionnaireIds.isEmpty()) {
            return 0L;
        }
        List<CompletableFuture<Long>> futures = new ArrayList<>(questionnaireIds.size());
        for (Integer id : questionnaireIds) {
            futures.add(CompletableFuture.supplyAsync(
                    () -> answerMapper.countLatestByQuestionnaire(null, id, null),
                    latestAnswerCountExecutor));
        }
        return futures.stream().map(CompletableFuture::join)
                .reduce(0L, Math::addExact);
    }
}
