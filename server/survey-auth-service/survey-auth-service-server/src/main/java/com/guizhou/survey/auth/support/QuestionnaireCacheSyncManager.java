package com.guizhou.survey.auth.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.QuestionnaireCacheSyncTaskVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.QuestionnaireSelectionState;
import com.guizhou.survey.common.auth.RedisKeyScanner;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.CacheMarkerDTO;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Asynchronous, cluster-wide single-flight sync of papers and role selection lists. */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireCacheSyncManager {
    private static final String LOCK = "survey:auth:questionnaire-cache-sync:lock";
    private static final String TASK_PREFIX = "survey:auth:questionnaire-cache-sync:task:";
    private static final Duration TASK_TTL = Duration.ofHours(24);
    private static final Duration LOCK_TTL = Duration.ofHours(2);
    private static final RedisScript<Long> RELEASE = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end", Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final ExamRoleMapper roles;
    private final ExamUserService users;
    private final ExamQuestionnaireSelectionCache cache;
    private final QuestionClient question;
    private final PlatformTransactionManager transactions;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("questionnaire-cache-sync-", 0).factory());

    public QuestionnaireCacheSyncTaskVO start() {
        String id = UUID.randomUUID().toString().replace("-", "");
        try {
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(LOCK, id, LOCK_TTL))) {
                String existing = redis.opsForValue().get(LOCK);
                QuestionnaireCacheSyncTaskVO running = find(existing);
                if (running != null && running.getStatus() != null && !running.getStatus().isTerminal()) return running;
                throw new BizException(ResultCode.BIZ_ERROR, "已有同步任务正在启动，请稍后重试");
            }
            QuestionnaireCacheSyncTaskVO task = new QuestionnaireCacheSyncTaskVO();
            task.setTaskId(id);
            task.setStatus(LoginSyncTaskStatus.PENDING);
            task.setMessage("同步任务已提交");
            try {
                save(task);
                executor.execute(() -> run(task));
            } catch (RuntimeException e) {
                release(id);
                throw e;
            }
            return task;
        } catch (BizException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("问卷缓存同步任务提交失败", e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "同步任务提交失败，请稍后重试");
        }
    }

    public QuestionnaireCacheSyncTaskVO get(String id) {
        QuestionnaireCacheSyncTaskVO task = find(id);
        if (task == null) throw new BizException(ResultCode.NOT_FOUND, "同步任务不存在或已过期");
        return task;
    }

    void run(QuestionnaireCacheSyncTaskVO task) {
        try {
            task.setStatus(LoginSyncTaskStatus.RUNNING);
            task.setStartedAt(System.currentTimeMillis());
            task.setMessage("正在同步问卷缓存");
            save(task);
            recoverMarkers();
            question.prepareCacheSync().orThrow();
            QuestionnaireSelectionState state = cache.state();
            String version = state.version();
            if (version == null) throw new IllegalStateException("问卷正在修改");

            List<Integer> paperIds = question.cacheSyncTargets().orThrow();
            if (paperIds == null) throw new IllegalStateException("问卷同步目标缺失");
            Set<Integer> roleIds = roleTargets();
            task.setPaperTotal(paperIds.size());
            task.setRoleTotal(roleIds.size());
            save(task);
            for (Integer id : paperIds) {
                Boolean cached = question.refreshCache(id).orThrow();
                if (cached == null) throw new IllegalStateException("整卷同步结果缺失");
                task.setPaperProcessed(task.getPaperProcessed() + 1);
                if (cached) task.setPaperCached(task.getPaperCached() + 1);
                advance(task);
            }
            for (Integer id : roleIds) {
                if (users.syncRoleQuestionnaires(id)) task.setRoleCached(task.getRoleCached() + 1);
                task.setRoleProcessed(task.getRoleProcessed() + 1);
                advance(task);
            }
            for (String key : RedisKeyScanner.scan(redis, RedisKeys.ROLE_QUESTIONNAIRE_PREFIX + "*")) {
                redis.delete(key);
            }
            if (!version.equals(state.version())) throw new IllegalStateException("同步期间问卷数据发生变化");
            task.setProgress(100);
            task.setStatus(LoginSyncTaskStatus.SUCCESS);
            task.setMessage("同步完成");
        } catch (Exception e) {
            log.warn("问卷缓存同步失败 taskId={}", task.getTaskId(), e);
            task.setStatus(LoginSyncTaskStatus.FAILED);
            task.setMessage("同步失败，请检查服务后重新执行");
        } finally {
            task.setFinishedAt(System.currentTimeMillis());
            try { save(task); } catch (RuntimeException e) { log.error("保存同步结果失败", e); }
            release(task.getTaskId());
        }
    }

    private Set<Integer> roleTargets() {
        Set<Integer> ids = new TreeSet<>();
        roles.selectList(new LambdaQueryWrapper<ExamRole>().select(ExamRole::getId)
                .eq(ExamRole::getStatus, 1)).forEach(role -> ids.add(role.getId()));
        for (String key : RedisKeyScanner.scan(redis, RedisKeys.QUESTIONNAIRE_SELECTION_PREFIX + "*")) {
            try {
                int id = Integer.parseInt(key.substring(RedisKeys.QUESTIONNAIRE_SELECTION_PREFIX.length()));
                if (id > 0) ids.add(id);
            } catch (NumberFormatException ignored) { }
        }
        return ids;
    }

    private void recoverMarkers() {
        for (Object field : cache.state().pending()) {
            String marker = field.toString();
            String[] parts = marker.split(":", 4);
            if (parts.length != 4) throw new IllegalStateException("无效的问卷缓存标记");
            if ("question".equals(parts[1])) {
                question.recoverCacheMarker(new CacheMarkerDTO(marker)).orThrow();
            } else if ("role".equals(parts[1])) {
                int id = Integer.parseInt(parts[2]);
                TransactionTemplate tx = new TransactionTemplate(transactions);
                tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                tx.executeWithoutResult(status -> {
                    roles.selectForUpdate(id);
                    cache.finishChange(marker);
                    if (cache.state().pending().contains(marker)) throw new IllegalStateException("角色缓存标记恢复失败");
                });
            } else {
                throw new IllegalStateException("未知的问卷缓存标记");
            }
        }
    }

    private void advance(QuestionnaireCacheSyncTaskVO task) {
        int total = task.getPaperTotal() + task.getRoleTotal();
        int done = task.getPaperProcessed() + task.getRoleProcessed();
        task.setProgress(total == 0 ? 0 : Math.min(99, done * 100 / total));
        save(task);
    }

    private QuestionnaireCacheSyncTaskVO find(String id) {
        if (id == null || !id.matches("[a-f0-9]{32}")) return null;
        try {
            String json = redis.opsForValue().get(TASK_PREFIX + id);
            return json == null ? null : mapper.readValue(json, QuestionnaireCacheSyncTaskVO.class);
        } catch (Exception e) {
            log.warn("读取问卷缓存同步任务失败", e);
            return null;
        }
    }

    private void save(QuestionnaireCacheSyncTaskVO task) {
        try {
            redis.opsForValue().set(TASK_PREFIX + task.getTaskId(), mapper.writeValueAsString(task), TASK_TTL);
        } catch (Exception e) {
            throw new IllegalStateException("保存同步任务失败", e);
        }
    }

    private void release(String id) {
        try { redis.execute(RELEASE, List.of(LOCK), id); }
        catch (Exception e) { log.warn("释放问卷缓存同步锁失败", e); }
    }

    @PreDestroy public void shutdown() { executor.shutdown(); }
}
