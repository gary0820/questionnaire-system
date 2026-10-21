package com.guizhou.survey.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 连通性自测：不启动 Web 容器，只验证「配置能加载 + MySQL 能连 + Redis 能读写」。
 *
 * <p>放在 auth 服务里，是因为它是唯一同时依赖 MySQL 和 Redis 的服务
 * （question / exam 只连库，report 两个都不连）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.cloud.nacos.discovery.enabled=false")
class ConnectivityTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void mysqlIsReachable() throws Exception {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1")) {
            assertTrue(rs.next(), "SELECT 1 应返回一行");
            assertEquals(1, rs.getInt(1));
            System.out.println("[OK] MySQL 连接正常 -> " + conn.getMetaData().getURL());
        }
    }

    @Test
    void redisIsReachable() {
        String key = "survey:connectivity:probe";
        redisTemplate.opsForValue().set(key, "pong");
        assertEquals("pong", redisTemplate.opsForValue().get(key));
        redisTemplate.delete(key);
        System.out.println("[OK] Redis 读写正常");
    }
}
