package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 应签名单按市州 / 区县的人数缓存（给 report 算提交进度当分母）。
 *
 * <p><b>为什么只缓存这两个接口</b>：它们是 auth 内部接口里最慢的两个
 * （一千万名单实测 1.1 / 1.4 秒），因为要 JOIN 角色映射再分组聚合，且结果只有几十行 ——
 * 几万人的输入、几十行的输出，正是缓存收益最高的形状。
 * 同族的 {@code /ids} 实测只有 47 毫秒，缓存它省不了什么，反而要多维护一批带游标的 key。
 *
 * <p><b>为什么是 5 分钟 TTL</b>：与 exam 侧地区报表缓存同一档（{@code PROFILE_CACHE_TTL}）。
 * 报表允许"几分钟前的人数"，不允许的是"名单改完还一直显示旧数"——后者靠下面的主动失效兜住。
 *
 * <p><b>为什么失效是整体清而不是按问卷删</b>：改一个角色的挂卷映射，会同时影响多套问卷的应签人数，
 * 调用方手里只有"改了哪个角色"，推不出该删哪几卷。全清的实现是 SCAN 前缀删除，
 * key 总数 = 问卷数 × 2，量级几十个，代价可以忽略。
 *
 * <p><b>为什么每个方法都吞异常</b>：缓存只是加速器。Redis 挂掉应该让报表变慢，
 * 不该让 report 拿到 500 —— 所以读失败返回 null（= 未命中，调用方查库），写失败只记日志。
 *
 * @author auth
 * @since 2026-11-03
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RegionCountCache {

    /** key 统一前缀；只在本服务内读写，跨服务的 key 才进 survey-common 的 RedisKeys */
    private static final String KEY_PREFIX = "survey:auth:region-";
    /** key = 前缀 + 问卷 id，value = List&lt;CityUserCountVO&gt; 的 JSON */
    private static final String CITY_PREFIX = KEY_PREFIX + "city:";
    /** key = 前缀 + 问卷 id，value = List&lt;CityCountyCountVO&gt; 的 JSON */
    private static final String COUNTY_PREFIX = KEY_PREFIX + "county:";
    /** 缓存有效期；名单写操作会主动失效，TTL 只兜底 */
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    /** SCAN 每批建议返回的 key 数，调大可减少往返次数，但单次耗时随之上升 */
    private static final int SCAN_BATCH_SIZE = 200;

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /** @return 缓存中的市州人数；null 表示未命中或缓存不可用，调用方应查库 */
    public List<CityUserCountVO> cityCounts(Integer questionnaireId) {
        return read(CITY_PREFIX + questionnaireId, new TypeReference<>() {});
    }

    /** 查库后回写市州人数 */
    public void cacheCityCounts(Integer questionnaireId, List<CityUserCountVO> rows) {
        write(CITY_PREFIX + questionnaireId, rows);
    }

    /** @return 缓存中的区县人数；null 表示未命中或缓存不可用，调用方应查库 */
    public List<CityCountyCountVO> countyCounts(Integer questionnaireId) {
        return read(COUNTY_PREFIX + questionnaireId, new TypeReference<>() {});
    }

    /** 查库后回写区县人数 */
    public void cacheCountyCounts(Integer questionnaireId, List<CityCountyCountVO> rows) {
        write(COUNTY_PREFIX + questionnaireId, rows);
    }

    /** 名单发生任何写入后调用：新增、编辑、启停、导入 */
    public void evictAll() {
        // SCAN 不用 KEYS：KEYS 会阻塞 Redis 单线程。这里是低频写操作，游标式扫描代价可接受。
        int removed = 0;
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions()
                .match(KEY_PREFIX + "*")
                .count(SCAN_BATCH_SIZE)
                .build())) {
            while (cursor.hasNext()) {
                redis.delete(cursor.next());
                removed++;
            }
        } catch (Exception e) {
            // 名单已经写进库了，清不掉缓存最多是报表晚 5 分钟更新，不能让写操作失败
            log.warn("[地区统计缓存] 失效失败，等待 TTL 自愈", e);
            return;
        }
        log.info("[地区统计缓存] 已清除 {} 个 key", removed);
    }

    private <T> List<T> read(String key, TypeReference<List<T>> type) {
        try {
            String json = redis.opsForValue().get(key);
            return json == null ? null : objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("[地区统计缓存] 读取失败，降级查库 key={}", key, e);
            return null;
        }
    }

    private void write(String key, List<?> rows) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(rows), CACHE_TTL);
        } catch (Exception e) {
            log.warn("[地区统计缓存] 写入失败，不影响本次查询 key={}", key, e);
        }
    }
}
