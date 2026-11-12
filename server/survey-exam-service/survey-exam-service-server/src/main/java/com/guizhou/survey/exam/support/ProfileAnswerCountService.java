package com.guizhou.survey.exam.support;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 已答卷按名单资料筛选时的精确计数。
 *
 * <p>宽条件可能命中几十万用户。直接 JOIN 会让 MySQL 串行执行几十万次
 * {@code idx_user_questionnaire_time} 随机查找；这里先取命中用户 ID，再按
 * 5000 个一批并行统计后求和。ID 数量过大时回退到数据库单条 JOIN，避免应用内存
 * 无上限增长。整个过程实时读取，不使用 Redis、缓存或近似行数。
 */
@Component
public class ProfileAnswerCountService {
    private static final int USER_ID_BATCH_SIZE = 5000;
    private static final int MAX_PARALLEL_USER_IDS = 2_000_000;

    private final AnswerMapper answerMapper;
    private final TaskExecutor submittedProfileQueryExecutor;

    public ProfileAnswerCountService(
            AnswerMapper answerMapper,
            @Qualifier("submittedProfileQueryExecutor")
                    TaskExecutor submittedProfileQueryExecutor) {
        this.answerMapper = answerMapper;
        this.submittedProfileQueryExecutor = submittedProfileQueryExecutor;
    }

    /** 统计当前全部已答卷。 */
    public long count(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county) {
        return count(userId, questionnaireId, realName, schoolName, city, county, null, null);
    }

    /** 按当前账号授权学校统计已答卷。 */
    public long count(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county,
            List<SchoolScopeVO> scopes) {
        return count(userId, questionnaireId, realName, schoolName, city, county, null, scopes);
    }

    /** 包含重复记录的导出按每次提交计数，不按人数去重。 */
    public long countRows(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county,
            List<SchoolScopeVO> scopes) {
        List<Long> userIds = answerMapper.selectProfileUserIds(
                userId, realName, schoolName, city, county, scopes);
        if (userIds.isEmpty()) {
            return 0L;
        }
        if (userIds.size() > MAX_PARALLEL_USER_IDS) {
            return answerMapper.countRowsByProfile(
                    userId, questionnaireId, realName, schoolName, city, county, scopes);
        }

        List<CompletableFuture<Long>> futures = new ArrayList<>(
                (userIds.size() + USER_ID_BATCH_SIZE - 1) / USER_ID_BATCH_SIZE);
        for (int from = 0; from < userIds.size(); from += USER_ID_BATCH_SIZE) {
            List<Long> batch = List.copyOf(
                    userIds.subList(from, Math.min(from + USER_ID_BATCH_SIZE, userIds.size())));
            futures.add(CompletableFuture.supplyAsync(
                    () -> answerMapper.countRowsByUserIds(batch, questionnaireId),
                    submittedProfileQueryExecutor));
        }
        return futures.stream()
                .map(CompletableFuture::join)
                .reduce(0L, Math::addExact);
    }

    /** 包含重复记录导出时，按固定时间点统计全部提交行。 */
    public long countRowsBefore(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county,
            LocalDateTime cutoff,
            List<SchoolScopeVO> scopes) {
        List<Long> userIds = answerMapper.selectProfileUserIds(
                userId, realName, schoolName, city, county, scopes);
        if (userIds.isEmpty()) {
            return 0L;
        }
        if (userIds.size() > MAX_PARALLEL_USER_IDS) {
            return answerMapper.countRowsByProfileBefore(
                    userId, questionnaireId, realName, schoolName, city, county, scopes, cutoff);
        }
        List<CompletableFuture<Long>> futures = new ArrayList<>(
                (userIds.size() + USER_ID_BATCH_SIZE - 1) / USER_ID_BATCH_SIZE);
        for (int from = 0; from < userIds.size(); from += USER_ID_BATCH_SIZE) {
            List<Long> batch = List.copyOf(
                    userIds.subList(from, Math.min(from + USER_ID_BATCH_SIZE, userIds.size())));
            futures.add(CompletableFuture.supplyAsync(
                    () -> answerMapper.countRowsByUserIdsBefore(batch, questionnaireId, cutoff),
                    submittedProfileQueryExecutor));
        }
        return futures.stream()
                .map(CompletableFuture::join)
                .reduce(0L, Math::addExact);
    }

    /** 统计导出任务固定时间点之前的已答卷。 */
    public long countBefore(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county,
            LocalDateTime cutoff) {
        return count(userId, questionnaireId, realName, schoolName, city, county, cutoff, null);
    }

    /** 按当前账号授权学校和导出时间点统计已答卷。 */
    public long countBefore(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county,
            LocalDateTime cutoff,
            List<SchoolScopeVO> scopes) {
        return count(userId, questionnaireId, realName, schoolName, city, county, cutoff, scopes);
    }

    private long count(
            Long userId,
            Integer questionnaireId,
            String realName,
            String schoolName,
            String city,
            String county,
            LocalDateTime cutoff,
            List<SchoolScopeVO> scopes) {
        List<Long> userIds = answerMapper.selectProfileUserIds(
                userId, realName, schoolName, city, county, scopes);
        if (userIds.isEmpty()) {
            return 0L;
        }
        if (userIds.size() > MAX_PARALLEL_USER_IDS) {
            return cutoff == null
                    ? answerMapper.countByProfile(
                            userId, questionnaireId, realName, schoolName, city, county, scopes)
                    : answerMapper.countByProfileBefore(
                            userId, questionnaireId, realName, schoolName, city, county, scopes, cutoff);
        }

        List<CompletableFuture<Long>> futures = new ArrayList<>(
                (userIds.size() + USER_ID_BATCH_SIZE - 1) / USER_ID_BATCH_SIZE);
        for (int from = 0; from < userIds.size(); from += USER_ID_BATCH_SIZE) {
            List<Long> batch = List.copyOf(
                    userIds.subList(from, Math.min(from + USER_ID_BATCH_SIZE, userIds.size())));
            futures.add(CompletableFuture.supplyAsync(
                    () -> answerMapper.countByUserIds(batch, questionnaireId, cutoff),
                    submittedProfileQueryExecutor));
        }
        return futures.stream()
                .map(CompletableFuture::join)
                .reduce(0L, Math::addExact);
    }
}
