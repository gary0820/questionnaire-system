package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 答卷者档案摘要缓存：{@code userId → UserBriefVO}。
 *
 * <p><b>服务谁</b>：exam / report 通过 Feign 批量取人（innerUserBrief），
 * 一份问卷几万个答卷 id，每次都分批 IN 查库是导出和报表的主要耗时之一。
 *
 * <p><b>为什么没有"完整标记 / 脏标记"</b>：登录快照承担着「miss 即账号不存在」的判定，
 * 缺一条就是误拒；这里 miss 的语义只是"回查一次库"，错了顶多慢一点，不会错。
 * 所以不需要状态键 —— 写失败记条日志，等下次写操作或回填自然补上。
 * 两个缓存长得像，但这个结论别照搬：要不要状态键取决于 miss 的语义，不取决于"它是缓存"。
 *
 * <p><b>失效点</b>：UserBriefVO 的可变字段是 realName / schoolName / city / county，
 * 只有 create / update / import 三个入口会碰它们（启停、重置密码都不影响）。
 * 策略与登录快照一致：写操作直接重写这一条，不删。
 *
 * <p><b>为什么读写都吞异常</b>：Redis 只是加速器，读失败按全 miss 处理（查库），
 * 写失败只记日志。
 *
 * @author auth
 * @since 2026-11-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserBriefCache {

    /** 全局一个 Hash：field = userId，value = UserBriefVO JSON；v2 增加 schoolId。 */
    private static final String KEY = "survey:auth:user-brief:v2";
    /** 单次 HMGET / HMSET 的字段数上限，避免一条命令参数过多 */
    private static final int CHUNK_SIZE = 1000;

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /**
     * 批量取缓存。
     *
     * @return key = 命中的 id，value = 缓存的摘要；没命中的不出现在返回值里，由调用方查库回填
     */
    public Map<Long, UserBriefVO> get(Collection<Long> ids) {
        Map<Long, UserBriefVO> hit = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return hit;
        }
        List<String> fields = ids.stream().map(String::valueOf).distinct().toList();
        try {
            for (int from = 0; from < fields.size(); from += CHUNK_SIZE) {
                List<Object> values = redis.opsForHash().multiGet(
                        KEY, new ArrayList<>(fields.subList(from, Math.min(from + CHUNK_SIZE, fields.size()))));
                for (int i = 0; i < values.size(); i++) {
                    Object v = values.get(i);
                    if (v == null) {
                        continue;
                    }
                    try {
                        UserBriefVO vo = objectMapper.readValue(v.toString(), UserBriefVO.class);
                        hit.put(vo.getId(), vo);
                    } catch (Exception e) {
                        // 单条坏了只当这条没缓存，别让一条脏数据毁掉整批
                        log.warn("[档案缓存] 反序列化失败，按 miss 处理 field={}", fields.get(from + i));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[档案缓存] 读取失败，按全 miss 处理 count={}", fields.size(), e);
            hit.clear();
        }
        return hit;
    }

    /** 写一条（create / update 后重写，不删） */
    public void put(UserBriefVO vo) {
        if (vo == null || vo.getId() == null) {
            return;
        }
        try {
            redis.opsForHash().put(KEY, String.valueOf(vo.getId()), objectMapper.writeValueAsString(vo));
        } catch (Exception e) {
            // miss 的语义是"回查库"，写失败不破坏正确性，记日志即可
            log.warn("[档案缓存] 写入失败 id={}", vo.getId(), e);
        }
    }

    /** 批量写（查库回填 / 导入后刷新），分批 HMSET */
    public void putAll(Collection<UserBriefVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        try {
            List<UserBriefVO> all = new ArrayList<>(list);
            for (int from = 0; from < all.size(); from += CHUNK_SIZE) {
                Map<String, String> chunk = new HashMap<>(CHUNK_SIZE);
                for (UserBriefVO vo : all.subList(from, Math.min(from + CHUNK_SIZE, all.size()))) {
                    chunk.put(String.valueOf(vo.getId()), objectMapper.writeValueAsString(vo));
                }
                redis.opsForHash().putAll(KEY, chunk);
            }
        } catch (Exception e) {
            log.warn("[档案缓存] 批量写入失败 count={}", list.size(), e);
        }
    }
}
