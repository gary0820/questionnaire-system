package com.guizhou.survey.exam.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.exam.api.dto.AnswerSpoolQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerSpoolPageVO;
import com.guizhou.survey.exam.api.vo.AnswerSpoolVO;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 交卷消息 Redis 暂存（spool）：投递失败的消息进 ZSET 排队，后台定时补投。
 * 与 RocketMQ 客户端的本地文件故障存储同理——MQ 抖动时消息先落 Redis，绝不回退业务库。
 *
 * <p>结构：ZSET，score = 下次补投时间戳；补投仍失败的按指数退避（5 秒起步、10 分钟封顶）重排，
 * {@value #MAX_RETRY} 次后转死信 ZSET 并 error 日志告警。多实例部署用 ZREM 原子认领，
 * 同一条只会被一个实例投出。
 *
 * <p>线上 Redis 是集群版（4 分片、读写分离）：普通读（ZRANGE 系列）可能落到尚未同步的只读副本，
 * 读出的只当候选；认领与搬迁一律以主节点上 ZREM 的返回值为准，不按副本读到的结果直接动数据。
 *
 * <p>管理端接口（列表/手动补投/转死信）也在这里：ZSET 无法按字段查，条目规模天然小
 * （非零即告警），全量读出后按 {@code spoolId} 过滤定位即可。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitSpool {

    /**
     * 两把键共用 {@code {answer-submit}} hash tag，保证落在同一个槽：转死信脚本同时操作两把键，
     * 集群上不同槽的多 key 脚本会被整段拒绝（CROSSSLOT）。
     */
    public static final String SPOOL_KEY = "exam:mq:spool:{answer-submit}";
    public static final String DEAD_KEY = "exam:mq:dead:{answer-submit}";

    /**
     * 待补投 → 死信的原子搬迁：主节点上 ZREM 成功才 ZADD，两步之间不会被插队或崩溃留下双份。
     * KEYS = {spool, dead}，ARGV = {成员 JSON, 转入时间戳}；返回 1 = 已搬迁，0 = 条目已不在待补投队列
     */
    private static final RedisScript<Boolean> MOVE_TO_DEAD_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('ZREM', KEYS[1], ARGV[1]) == 1 then
              redis.call('ZADD', KEYS[2], ARGV[2], ARGV[1])
              return 1
            end
            return 0
            """, Boolean.class);

    private static final long SCAN_INTERVAL_MILLIS = 3_000L;
    private static final long BASE_BACKOFF_MILLIS = 5_000L;
    private static final long MAX_BACKOFF_MILLIS = 600_000L;
    private static final int MAX_RETRY = 20;
    private static final int BATCH_SIZE = 100;
    private static final long CONFIRM_TIMEOUT_MILLIS = 3_000L;

    private final StringRedisTemplate redisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final ReturnedMessageMarker returnedMessageMarker;

    /** 投递失败的消息入队，score 取当前时间表示立即可以被补投扫描到 */
    public void save(AnswerSubmitMessage message) {
        SpoolEntry entry = new SpoolEntry();
        entry.setSpoolId(UUID.randomUUID().toString());
        entry.setUserId(message.getUserId());
        entry.setQuestionnaireId(message.getQuestionnaireId());
        entry.setAnswers(message.getAnswers());
        entry.setFirstFailAt(System.currentTimeMillis());
        try {
            redisTemplate.opsForZSet().add(SPOOL_KEY, objectMapper.writeValueAsString(entry),
                    System.currentTimeMillis());
        } catch (JsonProcessingException e) {
            log.error("交卷消息暂存 Redis 序列化失败，消息可能丢失。userId={}, questionnaireId={}",
                    message.getUserId(), message.getQuestionnaireId(), e);
        }
    }

    @Scheduled(fixedDelay = SCAN_INTERVAL_MILLIS)
    public void redeliver() {
        long now = System.currentTimeMillis();
        Set<String> dueEntries = redisTemplate.opsForZSet().rangeByScore(SPOOL_KEY, 0, now, 0, BATCH_SIZE);
        if (dueEntries == null || dueEntries.isEmpty()) {
            return;
        }
        for (String json : dueEntries) {
            if (redisTemplate.opsForZSet().remove(SPOOL_KEY, json) == 0) {
                continue;
            }
            SpoolEntry entry;
            try {
                entry = objectMapper.readValue(json, SpoolEntry.class);
            } catch (JsonProcessingException e) {
                log.error("暂存消息解析失败，转死信 ZSET。raw={}", json, e);
                redisTemplate.opsForZSet().add(DEAD_KEY, json, now);
                continue;
            }
            if (resend(entry)) {
                continue;
            }
            int failCount = entry.getFailCount() + 1;
            entry.setFailCount(failCount);
            if (failCount >= MAX_RETRY) {
                log.error("交卷消息补投{}次仍失败，转死信 ZSET 待人工处理。userId={}, questionnaireId={}",
                        failCount, entry.getUserId(), entry.getQuestionnaireId());
                redisTemplate.opsForZSet().add(DEAD_KEY, toJson(entry), now);
                continue;
            }
            log.warn("交卷消息补投失败，{}毫秒后第{}次重试。userId={}, questionnaireId={}",
                    backoffMillis(failCount), failCount, entry.getUserId(), entry.getQuestionnaireId());
            redisTemplate.opsForZSet().add(SPOOL_KEY, toJson(entry), now + backoffMillis(failCount));
        }
    }

    /** 管理端列表：两个 ZSET 全量读出合并（条目规模天然小），按状态过滤后内存分页 */
    public AnswerSpoolPageVO list(AnswerSpoolQueryDTO query) {
        List<AnswerSpoolVO> all = new ArrayList<>();
        collect(all, SPOOL_KEY, "spool");
        collect(all, DEAD_KEY, "dead");
        all.sort(Comparator.comparing(AnswerSpoolVO::getNextRetryAt,
                Comparator.nullsLast(Comparator.naturalOrder())));
        List<AnswerSpoolVO> filtered = query.getStatus() == null
                ? all
                : all.stream().filter(vo -> query.getStatus().equals(vo.getStatus())).toList();
        int from = (int) Math.min((query.getPage() - 1) * query.getSize(), filtered.size());
        int to = Math.min(from + query.getSize(), filtered.size());
        return new AnswerSpoolPageVO(filtered.size(), filtered.subList(from, to));
    }

    /** 手动重新投递：从任一 ZSET 摘除立即补投；失败则计数清零重排（人工干预视为新一轮） */
    public boolean redeliver(String spoolId) {
        SpoolLocation location = locate(spoolId);
        if (location == null) {
            return false;
        }
        // locate 的读可能来自只读副本：主节点 ZREM 返回 0 说明已被别的实例或定时扫描领走，不能再投一份
        if (redisTemplate.opsForZSet().remove(location.key(), location.json()) == 0) {
            return false;
        }
        location.entry().setFailCount(0);
        if (resend(location.entry())) {
            return true;
        }
        redisTemplate.opsForZSet().add(SPOOL_KEY, toJson(location.entry()), System.currentTimeMillis());
        return false;
    }

    /** 手动转死信：只对待补投队列生效 */
    public boolean moveToDead(String spoolId) {
        SpoolLocation location = locate(spoolId);
        if (location == null || DEAD_KEY.equals(location.key())) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.execute(MOVE_TO_DEAD_SCRIPT, List.of(SPOOL_KEY, DEAD_KEY),
                location.json(), String.valueOf(System.currentTimeMillis())));
    }

    /** 同步等 confirm 的补投：worker / 管理端是后台线程，不怕阻塞 */
    private boolean resend(SpoolEntry entry) {
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
        AnswerSubmitMessage message = new AnswerSubmitMessage(
                entry.getUserId(), entry.getQuestionnaireId(), entry.getAnswers());
        rabbitTemplate.convertAndSend(RabbitMqConfig.SUBMIT_EXCHANGE, RabbitMqConfig.SUBMIT_ROUTING_KEY,
                message, correlation);
        CorrelationData.Confirm confirm;
        try {
            confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException e) {
            return false;
        }
        return confirm != null && confirm.isAck() && !returnedMessageMarker.consume(correlation.getId());
    }

    private void collect(List<AnswerSpoolVO> target, String key, String status) {
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet().rangeWithScores(key, 0, -1);
        if (tuples == null) {
            return;
        }
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            try {
                SpoolEntry entry = objectMapper.readValue(tuple.getValue(), SpoolEntry.class);
                target.add(AnswerSpoolVO.builder()
                        .spoolId(entry.getSpoolId())
                        .userId(entry.getUserId())
                        .questionnaireId(entry.getQuestionnaireId())
                        .failCount(entry.getFailCount())
                        .firstFailAt(entry.getFirstFailAt())
                        .nextRetryAt("spool".equals(status) ? tuple.getScore().longValue() : null)
                        .status(status)
                        .build());
            } catch (JsonProcessingException e) {
                log.warn("暂存消息解析失败，管理端列表跳过该条。raw={}", tuple.getValue());
            }
        }
    }

    private SpoolLocation locate(String spoolId) {
        for (String key : new String[]{SPOOL_KEY, DEAD_KEY}) {
            Set<String> members = redisTemplate.opsForZSet().range(key, 0, -1);
            if (members == null) {
                continue;
            }
            for (String json : members) {
                try {
                    SpoolEntry entry = objectMapper.readValue(json, SpoolEntry.class);
                    if (spoolId.equals(entry.getSpoolId())) {
                        return new SpoolLocation(key, json, entry);
                    }
                } catch (JsonProcessingException e) {
                    // 解析损坏的条目交给定时扫描转死信，这里跳过
                }
            }
        }
        return null;
    }

    private long backoffMillis(int failCount) {
        return Math.min(MAX_BACKOFF_MILLIS, BASE_BACKOFF_MILLIS * (1L << Math.min(failCount, 17)));
    }

    private String toJson(SpoolEntry entry) {
        try {
            return objectMapper.writeValueAsString(entry);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("SpoolEntry 序列化失败", e);
        }
    }

    private record SpoolLocation(String key, String json, SpoolEntry entry) {
    }

    @Data
    static class SpoolEntry {

        /** 管理端定位用的条目 ID */
        private String spoolId;

        private Long userId;

        private Integer questionnaireId;

        private String answers;

        /** 已补投失败次数 */
        private int failCount;

        /** 首次投递失败时间戳 */
        private long firstFailAt;
    }
}
