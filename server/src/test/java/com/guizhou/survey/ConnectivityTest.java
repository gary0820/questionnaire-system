package com.guizhou.survey;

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
 * <p>跑法：{@code mvn test}（或 IDEA 里右键运行）。
 * 放在这里的原因：启动前的环境问题（密码错、库名错、Redis 没起）都在这一步暴露，
 * 不用等到跑起来才去猜。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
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
