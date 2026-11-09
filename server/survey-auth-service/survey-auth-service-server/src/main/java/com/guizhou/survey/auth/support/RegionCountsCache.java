package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 地区分布统计缓存：{@code 一批 userId → GROUP BY 市/区县的人数}。
 *
 * <p><b>服务谁</b>：exam 的答卷报告按同一批答卷 id 反复算地区分布
 * （页面刷新、多张图表共用一份名单），每次都是一条 5 万 id 的 GROUP BY。
 * 缓存后第二次起是纯 Redis GET。
 *
 * <p><b>键为什么是「代次号 + 集合指纹」而不是像 brief 那样一条 id 一条</b>：
 * 统计的粒度是"整个集合"，改一个人所在区县，整批集合的结果都变了，
 * 没法按单条精确失效。所以用代次号：任何写操作 {@code INCR} 一次，
 * 旧代次的 key 永不再命中，靠 TTL 自然清理 —— 改完地区，下一查就是新值。
 * 这一点是硬要求：报表的档案摘要（brief 缓存）和地区分布如果不同步，
 * 「两处并排显示对不上就是 bug」（{@code AuthUserClient#countByCity} 的注释原话）。
 *
 * <p><b>为什么读写都吞异常</b>：Redis 只是加速器，读失败按 miss 处理（查库），
 * 写失败只记日志；{@code INCR gen} 失败同理 —— 旧结果最多再活一个 TTL。
 *
 * @author auth
 * @since 2026-11-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RegionCountsCache {

    /** 代次号：写操作 INCR 一次，旧代次的缓存键全部作废 */
    private static final String GEN_KEY = "survey:auth:region-counts:gen";
    private static final String KEY_PREFIX = "survey:auth:region-counts:";
    /** 30 分钟：防不同集合的 key 越积越多；代次号负责正确性，TTL 只负责打扫 */
    private static final Duration TTL = Duration.ofMinutes(30);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    private static final TypeReference<List<UserRegionCountVO>> TYPE =
            new TypeReference<>() {
            };

    /**
     * 取缓存的统计结果。
     *
     * @param distinctIds 已去重的 id 集合（本方法内部负责排序，保证同一集合同指纹）
     * @return 命中的统计结果；miss / Redis 异常 / 反序列化失败一律返回 null，调用方查库
     */
    public List<UserRegionCountVO> get(List<Long> distinctIds) {
        try {
            String gen = redis.opsForValue().get(GEN_KEY);
            if (gen == null) {
                return null;
            }
            String json = redis.opsForValue().get(KEY_PREFIX + gen + ":" + fingerprint(distinctIds));
            return json == null ? null : objectMapper.readValue(json, TYPE);
        } catch (Exception e) {
            log.warn("[地区统计缓存] 读取失败，按 miss 处理 ids={}", distinctIds.size(), e);
            return null;
        }
    }

    /** 写入统计结果（查库后回填）。代次键尚不存在时落一个 "0"，保证 get 能按同代次命中 */
    public void put(List<Long> distinctIds, List<UserRegionCountVO> result) {
        try {
            String gen = redis.opsForValue().get(GEN_KEY);
            if (gen == null) {
                // ⚠️ 这里必须落键：get 对「gen 键不存在」返回 miss，如果 put 只按
                // 隐式的 "0" 拼 key 而不写 GEN_KEY，写进去的就是永远读不到的死数据
                redis.opsForValue().set(GEN_KEY, "0");
                gen = "0";
            }
            redis.opsForValue().set(KEY_PREFIX + gen + ":" + fingerprint(distinctIds),
                    objectMapper.writeValueAsString(result == null ? List.of() : result), TTL);
        } catch (Exception e) {
            log.warn("[地区统计缓存] 写入失败 ids={}", distinctIds == null ? 0 : distinctIds.size(), e);
        }
    }

    /** 写操作后调用：换代次，所有旧集合的缓存立刻作废（不删 key，靠 TTL 打扫） */
    public void invalidate() {
        try {
            redis.opsForValue().increment(GEN_KEY);
        } catch (Exception e) {
            // INCR 失败的后果只是"多活一个 TTL 的旧统计"，可接受；不抛出
            log.warn("[地区统计缓存] 换代次失败，旧结果最多再存活一个 TTL", e);
        }
    }

    /**
     * 集合指纹：排序去重后逗号拼接，SHA-256 取前 32 个 hex 字符。
     *
     * <p>调用方保证去重；这里排序是为了「同一批人换序传入 → 同一个键」。
     * 5 万个 id 拼接约 1MB，digest 一次毫秒级，相比 5 万 id 的 GROUP BY 可以忽略。
     */
    private static String fingerprint(List<Long> ids) throws Exception {
        String joined = ids.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(joined.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(32);
        for (int i = 0; i < 16; i++) {
            sb.append(String.format("%02x", digest[i]));
        }
        return sb.toString();
    }
}
