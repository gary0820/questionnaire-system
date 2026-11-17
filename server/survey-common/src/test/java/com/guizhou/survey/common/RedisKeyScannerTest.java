package com.guizhou.survey.common;

import com.guizhou.survey.common.auth.RedisKeyScanner;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisClusterConnection;
import org.springframework.data.redis.connection.RedisClusterNode;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisKeyScannerTest {
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void scansAllClusterPrimariesAndSkipsReplicas() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        RedisClusterConnection cluster = mock(RedisClusterConnection.class);
        RedisClusterNode first = mock(RedisClusterNode.class);
        RedisClusterNode second = mock(RedisClusterNode.class);
        RedisClusterNode replica = mock(RedisClusterNode.class);
        when(cluster.clusterGetNodes()).thenReturn(List.of(first, second, replica));
        when(first.isMaster()).thenReturn(true);
        when(second.isMaster()).thenReturn(true);
        when(first.isConnected()).thenReturn(true);
        when(second.isConnected()).thenReturn(true);
        Cursor<byte[]> firstCursor = mock(Cursor.class);
        Cursor<byte[]> secondCursor = mock(Cursor.class);
        doAnswer(invocation -> {
            invocation.<Consumer<byte[]>>getArgument(0).accept("paper:1".getBytes(StandardCharsets.UTF_8));
            return null;
        }).when(firstCursor).forEachRemaining(any());
        doAnswer(invocation -> {
            invocation.<Consumer<byte[]>>getArgument(0).accept("paper:2".getBytes(StandardCharsets.UTF_8));
            return null;
        }).when(secondCursor).forEachRemaining(any());
        when(cluster.scan(any(RedisClusterNode.class), any(ScanOptions.class))).thenAnswer(invocation ->
                invocation.getArgument(0) == first ? firstCursor : secondCursor);
        when(redis.execute(any(RedisCallback.class))).thenAnswer(invocation ->
                ((RedisCallback) invocation.getArgument(0)).doInRedis(cluster));

        assertEquals(Set.of("paper:1", "paper:2"), RedisKeyScanner.scan(redis, "paper:*"));
        verify(cluster, never()).scan(org.mockito.ArgumentMatchers.eq(replica), any(ScanOptions.class));
    }
}
