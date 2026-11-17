package com.guizhou.survey.common.auth;

import org.springframework.data.redis.connection.RedisClusterConnection;
import org.springframework.data.redis.connection.RedisClusterNode;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;

/** SCAN every primary in cluster mode; never issue KEYS or a cross-slot multi-key command. */
public final class RedisKeyScanner {
    private RedisKeyScanner() { }

    public static Set<String> scan(StringRedisTemplate redis, String pattern) {
        Set<String> result = redis.execute((RedisCallback<Set<String>>) connection -> {
            Set<String> keys = new LinkedHashSet<>();
            ScanOptions options = ScanOptions.scanOptions().match(pattern).count(200).build();
            if (connection instanceof RedisClusterConnection cluster) {
                int masters = 0;
                for (RedisClusterNode node : cluster.clusterGetNodes()) {
                    if (!node.isMaster()) continue;
                    if (!node.isConnected() || node.isMarkedAsFail()) {
                        throw new IllegalStateException("Redis 主节点不可用，无法完成缓存扫描");
                    }
                    masters++;
                    try (Cursor<byte[]> cursor = cluster.scan(node, options)) {
                        cursor.forEachRemaining(key -> keys.add(new String(key, StandardCharsets.UTF_8)));
                    }
                }
                if (masters == 0) throw new IllegalStateException("Redis 集群未发现主节点");
            } else {
                try (Cursor<byte[]> cursor = connection.scan(options)) {
                    cursor.forEachRemaining(key -> keys.add(new String(key, StandardCharsets.UTF_8)));
                }
            }
            return keys;
        });
        if (result == null) throw new IllegalStateException("Redis 缓存扫描失败");
        return result;
    }
}
