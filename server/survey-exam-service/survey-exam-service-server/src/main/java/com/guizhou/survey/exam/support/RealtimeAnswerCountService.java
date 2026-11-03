package com.guizhou.survey.exam.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 实时精确统计全部答卷。
 *
 * <p>InnoDB 的全局 COUNT(*) 仍需遍历约 5000 万个二级索引条目。这里按提交时间把
 * 同一份索引拆成四个互不重叠的范围并行统计，再求和；不引入总数缓存、定时任务或
 * 额外数据表，新增答卷仍会进入下一次查询结果。
 */
@Component
public class RealtimeAnswerCountService {
    private static final int BUCKET_COUNT = 4;

    private final AnswerMapper answerMapper;
    private final TaskExecutor answerCountExecutor;

    public RealtimeAnswerCountService(
            AnswerMapper answerMapper,
            @Qualifier("answerCountExecutor") TaskExecutor answerCountExecutor) {
        this.answerMapper = answerMapper;
        this.answerCountExecutor = answerCountExecutor;
    }

    /** 返回当前全部答卷的精确总数。 */
    public long countAll() {
        LocalDateTime minCreateTime = answerMapper.selectMinCreateTime();
        if (minCreateTime == null) {
            return 0L;
        }
        LocalDateTime maxCreateTime = answerMapper.selectMaxCreateTime();
        if (maxCreateTime == null) {
            return 0L;
        }

        long spanSeconds = Duration.between(minCreateTime, maxCreateTime).getSeconds();
        if (spanSeconds < BUCKET_COUNT) {
            // 数据很少时并行查询的调度开销更大，直接使用普通 COUNT(*)。
            return answerMapper.selectCount(new LambdaQueryWrapper<Answer>());
        }

        List<CompletableFuture<Long>> futures = new ArrayList<>(BUCKET_COUNT);
        for (int bucket = 0; bucket < BUCKET_COUNT; bucket++) {
            LocalDateTime from = bucketStart(minCreateTime, spanSeconds, bucket);
            if (bucket == BUCKET_COUNT - 1) {
                futures.add(CompletableFuture.supplyAsync(
                        () -> answerMapper.countByCreateTimeFrom(from),
                        answerCountExecutor));
            } else {
                LocalDateTime to = bucketStart(minCreateTime, spanSeconds, bucket + 1);
                futures.add(CompletableFuture.supplyAsync(
                        () -> answerMapper.countByCreateTimeRange(from, to),
                        answerCountExecutor));
            }
        }

        return futures.stream()
                .map(CompletableFuture::join)
                .reduce(0L, Math::addExact);
    }

    private LocalDateTime bucketStart(
            LocalDateTime minCreateTime, long spanSeconds, int bucket) {
        return minCreateTime.plusSeconds(spanSeconds * bucket / BUCKET_COUNT);
    }
}
