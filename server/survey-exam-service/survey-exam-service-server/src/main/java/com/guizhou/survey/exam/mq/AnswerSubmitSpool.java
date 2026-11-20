package com.guizhou.survey.exam.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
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
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 交卷消息 Redis 暂存：用可恢复的 processing 租约替代“先 ZREM、再发送”。
 *
 * <p>状态机：pending → processing(leaseUntil) → 删除 / pending(退避) / dead。
 * 只有拿到 MQ publisher confirm 才会删除 processing；进程在任意一步崩溃，
 * 租约到期后会自动回到 pending，重复投递再由消费端 submissionId 幂等消化。
 *
 * <p>所有 key 共用 {@code {answer-submit}} hash tag，保证 Redis 集群下多 key Lua 同槽。
 * payload Hash 不设 TTL，避免用户答卷在补投完成前过期。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitSpool {

    /** 消息正文：field = submissionId（旧数据为 spoolId） */
    public static final String PAYLOAD_KEY = "exam:mq:answer-spool:payload:{answer-submit}";
    /** 待补投：member = submissionId，score = nextRetryAt */
    public static final String SPOOL_KEY = "exam:mq:answer-spool:pending:{answer-submit}";
    /** 处理中：member = submissionId，score = leaseUntil */
    public static final String PROCESSING_KEY = "exam:mq:answer-spool:processing:{answer-submit}";
    /** 死信：member = submissionId，score = deadAt */
    public static final String DEAD_KEY = "exam:mq:answer-spool:dead:{answer-submit}";

    /** 旧版 ZSET 结构，只用于上线后的懒迁移 */
    public static final String LEGACY_SPOOL_KEY = "exam:mq:spool:{answer-submit}";
    public static final String LEGACY_DEAD_KEY = "exam:mq:dead:{answer-submit}";

    private static final String INVALID_PAYLOAD_ERROR =
            "暂存数据｜payload 缺失或 JSON 无法解析｜建议：按记录 ID 核对 Redis 内容和实例日志";

    private static final long SCAN_INTERVAL_MILLIS = 3_000L;
    private static final long BASE_BACKOFF_MILLIS = 5_000L;
    private static final long MAX_BACKOFF_MILLIS = 600_000L;
    private static final int MAX_RETRY = 20;
    private static final int CLAIM_BATCH_SIZE = 10;
    private static final long PROCESSING_LEASE_MILLIS = 60_000L;
    private static final long CONFIRM_TIMEOUT_MILLIS = 3_000L;

    private static final RedisScript<Long> SAVE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('HEXISTS', KEYS[1], ARGV[1]) == 1 then
              local raw = redis.call('HGET', KEYS[1], ARGV[1])
              local decoded, entry = pcall(cjson.decode, raw)
              if decoded and type(entry) == 'table' then
                entry['failureReason'] = ARGV[4]
                redis.call('HSET', KEYS[1], ARGV[1], cjson.encode(entry))
              end
              return 0
            end
            redis.call('HSET', KEYS[1], ARGV[1], ARGV[2])
            redis.call('ZADD', KEYS[2], ARGV[3], ARGV[1])
            return 1
            """, Long.class);

    private static final RedisScript<List> CLAIM_SCRIPT = new DefaultRedisScript<>("""
            local ids = redis.call('ZRANGEBYSCORE', KEYS[1], '-inf', ARGV[1], 'LIMIT', 0, ARGV[3])
            local claimed = {}
            for _, id in ipairs(ids) do
              if redis.call('ZREM', KEYS[1], id) == 1 then
                redis.call('ZADD', KEYS[2], ARGV[2], id)
                table.insert(claimed, id)
              end
            end
            return claimed
            """, List.class);

    private static final RedisScript<Long> COMPLETE_SCRIPT = new DefaultRedisScript<>("""
            local removed = redis.call('ZREM', KEYS[1], ARGV[1])
            removed = removed + redis.call('ZREM', KEYS[3], ARGV[1])
            removed = removed + redis.call('ZREM', KEYS[4], ARGV[1])
            if removed > 0 then
              redis.call('HDEL', KEYS[2], ARGV[1])
            end
            return removed
            """, Long.class);

    private static final RedisScript<Long> FAIL_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('ZREM', KEYS[1], ARGV[1]) == 0 then
              return 0
            end
            redis.call('HSET', KEYS[4], ARGV[1], ARGV[2])
            if tonumber(ARGV[5]) >= tonumber(ARGV[6]) then
              redis.call('ZADD', KEYS[3], ARGV[3], ARGV[1])
            else
              redis.call('ZADD', KEYS[2], ARGV[4], ARGV[1])
            end
            return 1
            """, Long.class);

    private static final RedisScript<Long> RECOVER_SCRIPT = new DefaultRedisScript<>("""
            local ids = redis.call('ZRANGEBYSCORE', KEYS[1], '-inf', ARGV[1], 'LIMIT', 0, ARGV[2])
            local moved = 0
            for _, id in ipairs(ids) do
              if redis.call('ZREM', KEYS[1], id) == 1 then
                local raw = redis.call('HGET', KEYS[4], id)
                if raw then
                  local decoded, entry = pcall(cjson.decode, raw)
                  if not decoded or type(entry) ~= 'table' then
                    redis.call('ZADD', KEYS[3], ARGV[1], id)
                  else
                    local failCount = tonumber(entry['failCount'] or 0) + 1
                    entry['failCount'] = failCount
                    entry['failureReason'] = '自动补投｜处理租约过期｜应用可能中断、重启或投递阻塞｜建议：按 submissionId 查询实例日志'
                    redis.call('HSET', KEYS[4], id, cjson.encode(entry))
                    if failCount >= tonumber(ARGV[3]) then
                      redis.call('ZADD', KEYS[3], ARGV[1], id)
                    else
                      local exponent = math.min(failCount, 17)
                      local delay = math.min(tonumber(ARGV[5]), tonumber(ARGV[4]) * (2 ^ exponent))
                      redis.call('ZADD', KEYS[2], tostring(tonumber(ARGV[1]) + delay), id)
                    end
                  end
                else
                  redis.call('ZADD', KEYS[3], ARGV[1], id)
                end
                moved = moved + 1
              end
            end
            return moved
            """, Long.class);

    private static final RedisScript<Long> REDELIVER_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('HEXISTS', KEYS[4], ARGV[1]) == 0 then
              return 0
            end
            local removed = redis.call('ZREM', KEYS[1], ARGV[1])
            removed = removed + redis.call('ZREM', KEYS[3], ARGV[1])
            if removed == 0 then
              -- 人工强制重投允许接管 processing；后续成功删除不依赖租约。
              if redis.call('ZSCORE', KEYS[2], ARGV[1]) == false then
                return 0
              end
            end
            local raw = redis.call('HGET', KEYS[4], ARGV[1])
            local decoded, entry = pcall(cjson.decode, raw)
            if decoded and type(entry) == 'table' then
              entry['failCount'] = 0
              redis.call('HSET', KEYS[4], ARGV[1], cjson.encode(entry))
            end
            redis.call('ZADD', KEYS[2], ARGV[2], ARGV[1])
            return 1
            """, Long.class);

    private static final RedisScript<Long> MOVE_TO_DEAD_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('ZREM', KEYS[1], ARGV[1]) == 1 then
              redis.call('ZADD', KEYS[2], ARGV[2], ARGV[1])
              return 1
            end
            return 0
            """, Long.class);

    private static final RedisScript<Long> MIGRATE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('ZREM', KEYS[1], ARGV[1]) == 1 then
              if redis.call('HEXISTS', KEYS[2], ARGV[2]) == 0 then
                redis.call('HSET', KEYS[2], ARGV[2], ARGV[3])
              end
              redis.call('ZADD', KEYS[3], ARGV[4], ARGV[2])
              return 1
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    /** 兼容旧调用；真实投递链路应传失败原因。 */
    public void save(AnswerSubmitMessage message) {
        save(message, "投递失败");
    }

    /** 投递失败时同步写入持久暂存；同一 submissionId 重复调用不会生成第二条。 */
    public void save(AnswerSubmitMessage message, String failureReason) {
        String submissionId = message.getSubmissionId();
        if (!StringUtils.hasText(submissionId)) {
            throw new IllegalArgumentException("交卷暂存缺少 submissionId");
        }
        SpoolEntry entry = new SpoolEntry();
        entry.setSpoolId(submissionId);
        entry.setSubmissionId(submissionId);
        entry.setUserId(message.getUserId());
        entry.setQuestionnaireId(message.getQuestionnaireId());
        entry.setAnswers(message.getAnswers());
        entry.setFirstFailAt(System.currentTimeMillis());
        entry.setFailureReason(normalizeFailureReason(failureReason));

        Long saved = redisTemplate.execute(SAVE_SCRIPT, List.of(PAYLOAD_KEY, SPOOL_KEY),
                submissionId, toJson(entry), String.valueOf(System.currentTimeMillis()),
                entry.getFailureReason());
        if (Long.valueOf(1L).equals(saved)) {
            log.warn("交卷消息已进入 Redis 暂存。submissionId={}, userId={}, questionnaireId={}, reason={}",
                    submissionId, message.getUserId(), message.getQuestionnaireId(), entry.getFailureReason());
        }
    }

    @Scheduled(fixedDelay = SCAN_INTERVAL_MILLIS)
    public void redeliver() {
        try {
            migrateLegacy();
        } catch (RuntimeException e) {
            log.error("交卷旧版暂存迁移失败，下轮重试", e);
        }
        try {
            recoverExpired();
        } catch (RuntimeException e) {
            log.error("交卷 processing 租约回收失败，下轮重试", e);
        }
        try {
            List<String> claimed = claimDue();
            for (String submissionId : claimed) {
                try {
                    processClaimed(submissionId);
                } catch (RuntimeException e) {
                    log.error("交卷暂存补投异常，等待租约回收。submissionId={}", submissionId, e);
                }
            }
        } catch (RuntimeException e) {
            log.error("交卷暂存扫描失败，下轮重试", e);
        }
    }

    /** 管理端列表：三态 ZSET 合并，payload 单独读取，按需内存分页。 */
    public AnswerSpoolPageVO list(AnswerSpoolQueryDTO query) {
        Map<String, PayloadView> payloads = loadAllPayloads();
        List<AnswerSpoolVO> all = new ArrayList<>();
        collect(all, payloads, SPOOL_KEY, "spool");
        collect(all, payloads, PROCESSING_KEY, "processing");
        collect(all, payloads, DEAD_KEY, "dead");
        all.sort(Comparator.comparing(AnswerSpoolVO::getNextRetryAt,
                Comparator.nullsLast(Comparator.naturalOrder())));
        List<AnswerSpoolVO> filtered = query.getStatus() == null
                ? all
                : all.stream().filter(vo -> query.getStatus().equals(vo.getStatus())).toList();
        int from = (int) Math.min((query.getPage() - 1) * query.getSize(), filtered.size());
        int to = Math.min(from + query.getSize(), filtered.size());
        return new AnswerSpoolPageVO(filtered.size(), filtered.subList(from, to));
    }

    /**
     * 手动重新投递：从 pending、processing 或 dead 原子认领到 processing，再同步等 confirm。
     * 成功后无论租约是否到期都直接清理；失败时按普通补投规则重新排队。
     */
    public boolean redeliver(String spoolId) {
        if (!StringUtils.hasText(spoolId)) {
            return false;
        }
        long now = System.currentTimeMillis();
        Long claimed = redisTemplate.execute(REDELIVER_SCRIPT,
                List.of(SPOOL_KEY, PROCESSING_KEY, DEAD_KEY, PAYLOAD_KEY),
                spoolId, String.valueOf(now + PROCESSING_LEASE_MILLIS));
        if (!Long.valueOf(1L).equals(claimed)) {
            return false;
        }
        SpoolEntry entry = loadEntry(spoolId);
        if (entry == null) {
            moveProcessingToDead(spoolId);
            return false;
        }
        ResendResult result;
        try {
            result = resend(entry);
        } catch (RuntimeException e) {
            log.error("手动补投发送异常。submissionId={}", spoolId, e);
            result = ResendResult.failed(DeliveryFailureText.exception("手动重投",
                    "按 submissionId 查询实例日志和 RabbitMQ 状态", e));
        }
        if (result.sent()) {
            complete(spoolId);
            return true;
        }
        fail(entry, result.failureReason());
        return false;
    }

    /** 手动转死信：只对 pending 生效，processing 由租约自动恢复。 */
    public boolean moveToDead(String spoolId) {
        if (!StringUtils.hasText(spoolId)) {
            return false;
        }
        return Long.valueOf(1L).equals(redisTemplate.execute(MOVE_TO_DEAD_SCRIPT,
                List.of(SPOOL_KEY, DEAD_KEY), spoolId, String.valueOf(System.currentTimeMillis())));
    }

    private List<String> claimDue() {
        long now = System.currentTimeMillis();
        List<?> result = redisTemplate.execute(CLAIM_SCRIPT, List.of(SPOOL_KEY, PROCESSING_KEY),
                String.valueOf(now), String.valueOf(now + PROCESSING_LEASE_MILLIS),
                String.valueOf(CLAIM_BATCH_SIZE));
        if (result == null || result.isEmpty()) {
            return List.of();
        }
        List<String> ids = new ArrayList<>(result.size());
        for (Object value : result) {
            ids.add(String.valueOf(value));
        }
        return ids;
    }

    private void recoverExpired() {
        Long recovered = redisTemplate.execute(RECOVER_SCRIPT,
                List.of(PROCESSING_KEY, SPOOL_KEY, DEAD_KEY, PAYLOAD_KEY),
                String.valueOf(System.currentTimeMillis()), String.valueOf(CLAIM_BATCH_SIZE),
                String.valueOf(MAX_RETRY), String.valueOf(BASE_BACKOFF_MILLIS),
                String.valueOf(MAX_BACKOFF_MILLIS));
        if (recovered != null && recovered > 0) {
            log.error("发现{}条交卷消息 processing 租约过期，已重新入队或转死信", recovered);
        }
    }

    private void processClaimed(String submissionId) {
        SpoolEntry entry = loadEntry(submissionId);
        if (entry == null) {
            log.error("交卷暂存 payload 缺失或解析失败，转入死信等待人工处理。submissionId={}", submissionId);
            moveProcessingToDead(submissionId);
            return;
        }
        ResendResult result;
        try {
            result = resend(entry);
        } catch (RuntimeException e) {
            log.error("自动补投出现未识别异常，记录重新排队。submissionId={}", submissionId, e);
            result = ResendResult.failed(DeliveryFailureText.exception("自动补投",
                    "按 submissionId 查询服务日志和堆栈", e));
        }
        if (result.sent()) {
            complete(submissionId);
            return;
        }
        fail(entry, result.failureReason());
    }

    private ResendResult resend(SpoolEntry entry) {
        CorrelationData correlation = new CorrelationData(java.util.UUID.randomUUID().toString());
        AnswerSubmitMessage message = new AnswerSubmitMessage(entry.getSubmissionId(), entry.getUserId(),
                entry.getQuestionnaireId(), entry.getAnswers());
        try {
            rabbitTemplate.convertAndSend(RabbitMqConfig.SUBMIT_EXCHANGE, RabbitMqConfig.SUBMIT_ROUTING_KEY,
                    message, correlation);
        } catch (RuntimeException e) {
            // 通道创建超时等发送异常需要立即回到 pending，而不是等 processing 租约过期。
            RabbitChannelRecovery.abortTimedOutConnection(e);
            log.warn("交卷消息补投发送失败。submissionId={}", entry.getSubmissionId(), e);
            return ResendResult.failed(DeliveryFailureText.exception("补投发送",
                    "检查 RABBITMQ_HOST、端口、凭据、虚拟主机和网络", e));
        }
        CorrelationData.Confirm confirm;
        try {
            confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResendResult.failed(DeliveryFailureText.known("补投确认", "线程中断",
                    "等待补投发布确认时线程被中断", "检查服务停机和线程池状态"));
        } catch (ExecutionException e) {
            return ResendResult.failed(DeliveryFailureText.exception("补投确认",
                    "按 submissionId 查询发布确认和 Broker 日志", e));
        } catch (TimeoutException e) {
            return ResendResult.failed(DeliveryFailureText.known("补投确认", "发布确认超时",
                    "等待补投发布确认超过 " + CONFIRM_TIMEOUT_MILLIS + " 毫秒",
                    "检查 Broker 资源、网络和积压情况"));
        }
        if (correlation.getReturned() != null) {
            return ResendResult.failed(DeliveryFailureText.known("补投发送", "RabbitMQ 退回",
                    correlation.getReturned().getReplyCode() + " " + correlation.getReturned().getReplyText(),
                    "检查交换机、队列和绑定是否存在"));
        }
        if (confirm == null) {
            return ResendResult.failed(DeliveryFailureText.known("补投确认", "发布确认缺失",
                    "RabbitMQ 未返回补投发布确认", "检查发布确认配置和 Broker 日志"));
        }
        if (!confirm.isAck()) {
            String reason = confirm.getReason();
            return ResendResult.failed(DeliveryFailureText.known("补投确认", "发布 nack",
                    reason == null || reason.isBlank() ? "Broker 未提供原因" : reason,
                    "检查 Broker 资源、持久化状态和队列权限"));
        }
        return ResendResult.SUCCESS;
    }

    private void complete(String submissionId) {
        try {
            redisTemplate.execute(COMPLETE_SCRIPT,
                    List.of(PROCESSING_KEY, PAYLOAD_KEY, SPOOL_KEY, DEAD_KEY), submissionId);
        } catch (RuntimeException e) {
            // MQ 已确认但清理失败：租约到期后会重投，消费端 submissionId 幂等兜底。
            log.error("MQ 已确认，但清理 Redis processing 失败，等待租约回收。submissionId={}",
                    submissionId, e);
        }
    }

    private void fail(SpoolEntry entry, String failureReason) {
        int failCount = entry.getFailCount() + 1;
        entry.setFailCount(failCount);
        long now = System.currentTimeMillis();
        long nextRetryAt = now + backoffMillis(failCount);
        entry.setFailureReason(normalizeFailureReason(failureReason));
        Long moved = redisTemplate.execute(FAIL_SCRIPT,
                List.of(PROCESSING_KEY, SPOOL_KEY, DEAD_KEY, PAYLOAD_KEY),
                entry.getSubmissionId(), toJson(entry), String.valueOf(now),
                String.valueOf(nextRetryAt), String.valueOf(failCount), String.valueOf(MAX_RETRY));
        if (!Long.valueOf(1L).equals(moved)) {
            log.warn("交卷暂存租约已被回收，本次失败状态不再覆盖。submissionId={}", entry.getSubmissionId());
            return;
        }
        if (failCount >= MAX_RETRY) {
            log.error("交卷消息补投{}次仍失败，转死信。submissionId={}, userId={}, questionnaireId={}, reason={}",
                    failCount, entry.getSubmissionId(), entry.getUserId(), entry.getQuestionnaireId(),
                    entry.getFailureReason());
        } else {
            log.warn("交卷消息补投失败，{}毫秒后第{}次重试。submissionId={}, reason={}",
                    backoffMillis(failCount), failCount, entry.getSubmissionId(), entry.getFailureReason());
        }
    }

    private void moveProcessingToDead(String submissionId) {
        Long moved = redisTemplate.execute(MOVE_TO_DEAD_SCRIPT, List.of(PROCESSING_KEY, DEAD_KEY),
                submissionId, String.valueOf(System.currentTimeMillis()));
        if (!Long.valueOf(1L).equals(moved)) {
            log.warn("坏暂存消息转死信时租约已变化，保留当前状态。submissionId={}", submissionId);
        }
    }

    private void migrateLegacy() {
        migrateLegacyKey(LEGACY_SPOOL_KEY, SPOOL_KEY);
        migrateLegacyKey(LEGACY_DEAD_KEY, DEAD_KEY);
    }

    private void migrateLegacyKey(String legacyKey, String targetKey) {
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet().rangeWithScores(legacyKey, 0, -1);
        if (tuples == null || tuples.isEmpty()) {
            return;
        }
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            String raw = tuple.getValue();
            if (raw == null) {
                continue;
            }
            SpoolEntry entry;
            try {
                entry = objectMapper.readValue(raw, SpoolEntry.class);
            } catch (JsonProcessingException e) {
                log.error("旧版交卷暂存解析失败，保留原条目待人工处理。key={}, raw={}", legacyKey, raw, e);
                continue;
            }
            String field = StringUtils.hasText(entry.getSubmissionId()) ? entry.getSubmissionId() : entry.getSpoolId();
            if (!StringUtils.hasText(field)) {
                log.error("旧版交卷暂存缺少定位 ID，保留原条目待人工处理。key={}, raw={}", legacyKey, raw);
                continue;
            }
            entry.setSpoolId(field);
            Long migrated = redisTemplate.execute(MIGRATE_SCRIPT, List.of(legacyKey, PAYLOAD_KEY, targetKey),
                    raw, field, toJson(entry), String.valueOf(tuple.getScore() == null
                            ? System.currentTimeMillis() : tuple.getScore().longValue()));
            if (Long.valueOf(1L).equals(migrated)) {
                log.warn("旧版交卷暂存已迁移。from={}, submissionId={}", legacyKey, field);
            }
        }
    }

    private SpoolEntry loadEntry(String submissionId) {
        Object raw = redisTemplate.opsForHash().get(PAYLOAD_KEY, submissionId);
        if (raw == null) {
            log.error("交卷暂存 payload 缺失。submissionId={}", submissionId);
            return null;
        }
        try {
            return objectMapper.readValue(String.valueOf(raw), SpoolEntry.class);
        } catch (JsonProcessingException e) {
            log.error("交卷暂存 payload 解析失败。submissionId={}", submissionId, e);
            return null;
        }
    }

    private Map<String, PayloadView> loadAllPayloads() {
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(PAYLOAD_KEY);
        Map<String, PayloadView> result = new HashMap<>();
        for (Map.Entry<Object, Object> item : raw.entrySet()) {
            try {
                result.put(String.valueOf(item.getKey()),
                        new PayloadView(objectMapper.readValue(String.valueOf(item.getValue()), SpoolEntry.class), null));
            } catch (JsonProcessingException e) {
                log.warn("交卷暂存 payload 解析失败，管理端按坏数据处理。field={}", item.getKey());
                result.put(String.valueOf(item.getKey()), new PayloadView(null, INVALID_PAYLOAD_ERROR));
            }
        }
        return result;
    }

    private void collect(List<AnswerSpoolVO> target, Map<String, PayloadView> payloads,
                         String key, String status) {
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet().rangeWithScores(key, 0, -1);
        if (tuples == null) {
            return;
        }
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            String submissionId = tuple.getValue();
            if (submissionId == null) {
                continue;
            }
            Long timestamp = tuple.getScore() == null ? null : tuple.getScore().longValue();
            PayloadView view = payloads.get(submissionId);
            if (view == null || view.entry() == null) {
                target.add(AnswerSpoolVO.builder()
                        .spoolId(submissionId)
                        .nextRetryAt("dead".equals(status) ? null : timestamp)
                        .status(status)
                        .errorMessage(view == null ? INVALID_PAYLOAD_ERROR : view.errorMessage())
                        .build());
                continue;
            }
            SpoolEntry entry = view.entry();
            target.add(AnswerSpoolVO.builder()
                    .spoolId(entry.getSpoolId())
                    .userId(entry.getUserId())
                    .questionnaireId(entry.getQuestionnaireId())
                    .failCount(entry.getFailCount())
                    .firstFailAt(entry.getFirstFailAt())
                    .nextRetryAt("dead".equals(status) ? null : timestamp)
                    .status(status)
                    .failureReason(entry.getFailureReason())
                    .build());
        }
    }

    private String normalizeFailureReason(String reason) {
        return DeliveryFailureText.text(reason);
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

    @Data
    static class SpoolEntry {
        /** 管理端定位字段，新数据等于 submissionId，旧数据沿用原 spoolId */
        private String spoolId;

        /** 交卷意图稳定 ID；旧版本数据为空 */
        private String submissionId;

        /** 序列化为字符串，避免 Redis Lua cjson 在租约恢复时把 53 位以上整数转成 double 丢精度 */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long userId;

        private Integer questionnaireId;

        private String answers;

        /** 已知失败次数；processing 租约过期也计一次 */
        private int failCount;

        private long firstFailAt;

        /** 最近一次投递或补投失败原因，供管理端排查 */
        private String failureReason;
    }

    private record ResendResult(boolean sent, String failureReason) {
        private static final ResendResult SUCCESS = new ResendResult(true, null);

        private static ResendResult failed(String failureReason) {
            return new ResendResult(false, failureReason);
        }
    }

    private record PayloadView(SpoolEntry entry, String errorMessage) {
    }
}
