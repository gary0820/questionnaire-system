package com.guizhou.survey.exam.mq;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import com.guizhou.survey.exam.controller.AdminAnswerSpoolController;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.service.impl.AdminAnswerSpoolServiceImpl;
import com.guizhou.survey.exam.support.QueryConcurrencyGuard;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
import com.guizhou.survey.exam.support.SubmissionIdCodec;
import com.rabbitmq.client.Channel;
import org.mybatis.spring.SqlSessionTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 仅在专用容器中运行的真实 RabbitMQ、Redis 和补投接口故障测试。 */
class AnswerSubmitDeliveryFaultIT {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RabbitMqConfig topology = new RabbitMqConfig();
    private final String submissionId = UUID.randomUUID().toString();
    private final AnswerSubmitMessage message = new AnswerSubmitMessage(
            submissionId, 1001L, 9, "[{\"questionId\":1,\"value\":\"A\"}]");

    private CachingConnectionFactory observerFactory;
    private CachingConnectionFactory publisherFactory;
    private LettuceConnectionFactory redisFactory;
    private RabbitAdmin admin;
    private RabbitTemplate observer;
    private RecordingRabbitTemplate publisher;
    private StringRedisTemplate redis;
    private AnswerSubmitProducer producer;
    private AnswerSubmitSpool spool;
    private MockMvc spoolApi;
    private DropProxy proxy;
    private JdbcTemplate jdbc;
    private SimpleMessageListenerContainer listener;
    private AnnotationConfigApplicationContext scheduler;
    private final AtomicInteger acknowledged = new AtomicInteger();
    private final AtomicInteger rejected = new AtomicInteger();

    @BeforeEach
    void setUp(TestInfo testInfo) throws Exception {
        assertEquals("true", System.getProperty("mq.it.enabled"), "必须显式启用隔离集成测试");
        String vhost = System.getProperty("mq.it.rabbit.vhost", "");
        assertTrue(vhost.startsWith("codex-mq-it-"), "只允许使用专用测试 vhost");
        int rabbitPort = Integer.parseInt(System.getProperty("mq.it.rabbit.port"));
        int redisPort = Integer.parseInt(System.getProperty("mq.it.redis.port"));
        String username = System.getProperty("mq.it.rabbit.username");
        String password = System.getProperty("mq.it.rabbit.password");
        Path root = Path.of(System.getProperty("mq.it.projectRoot"));

        Properties devConfig = loadRabbitConfig(root.resolve("server/nacos/dev/survey-exam-service-server.yaml"));
        Properties prodConfig = loadRabbitConfig(root.resolve("server/nacos/prod/survey-exam-service-server.yaml"));
        for (Properties properties : List.of(devConfig, prodConfig)) {
            assertEquals("correlated", properties.getProperty("spring.rabbitmq.publisher-confirm-type"));
            assertEquals("true", properties.getProperty("spring.rabbitmq.publisher-returns"));
            assertEquals("true", properties.getProperty("spring.rabbitmq.template.mandatory"));
        }

        observerFactory = new CachingConnectionFactory("127.0.0.1", rabbitPort);
        observerFactory.setVirtualHost(vhost);
        observerFactory.setUsername(username);
        observerFactory.setPassword(password);
        admin = new RabbitAdmin(observerFactory);
        admin.declareExchange(topology.submitExchange());
        admin.declareExchange(topology.retryExchange());
        admin.declareExchange(topology.deadExchange());
        admin.declareQueue(topology.submitQueue());
        admin.declareQueue(topology.retryQueue());
        admin.declareQueue(topology.deadQueue());
        admin.declareBinding(topology.submitBinding());
        admin.declareBinding(topology.retryBinding());
        admin.declareBinding(topology.deadBinding());
        admin.purgeQueue(RabbitMqConfig.SUBMIT_QUEUE);
        admin.purgeQueue(RabbitMqConfig.RETRY_QUEUE);
        admin.purgeQueue(RabbitMqConfig.DEAD_QUEUE);
        observer = new RabbitTemplate(observerFactory);
        observer.setMessageConverter(topology.jacksonMessageConverter());

        redisFactory = new LettuceConnectionFactory(new RedisStandaloneConfiguration("127.0.0.1", redisPort));
        redisFactory.afterPropertiesSet();
        redisFactory.start();
        redis = new StringRedisTemplate(redisFactory);
        redis.afterPropertiesSet();

        proxy = new DropProxy(rabbitPort);
        publisherFactory = new CachingConnectionFactory("127.0.0.1", proxy.port());
        publisherFactory.setVirtualHost(vhost);
        publisherFactory.setUsername(username);
        publisherFactory.setPassword(password);
        topology.rabbitIoTimeouts().customize(publisherFactory.getRabbitConnectionFactory());
        if (testInfo.getTestMethod().orElseThrow().getName().equals("repeatedTimeoutsStillRecoverAutomatically")) {
            publisherFactory.getRabbitConnectionFactory().setRequestedChannelMax(3);
        }
        publisherFactory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.valueOf(
                devConfig.getProperty("spring.rabbitmq.publisher-confirm-type").toUpperCase(Locale.ROOT)));
        publisherFactory.setPublisherReturns(Boolean.parseBoolean(
                devConfig.getProperty("spring.rabbitmq.publisher-returns")));
        publisher = new RecordingRabbitTemplate(publisherFactory);
        publisher.setMandatory(Boolean.parseBoolean(devConfig.getProperty("spring.rabbitmq.template.mandatory")));
        publisher.setMessageConverter(topology.jacksonMessageConverter());
        spool = new AnswerSubmitSpool(redis, publisher, objectMapper);
        producer = new AnswerSubmitProducer(publisher, spool);
        spoolApi = MockMvcBuilders.standaloneSetup(
                new AdminAnswerSpoolController(new AdminAnswerSpoolServiceImpl(spool))).build();

        // 预热发布连接，确保后续丢弃的是已建立连接上的发布帧，而不是握手数据。
        AnswerSubmitMessage warmup = new AnswerSubmitMessage(UUID.randomUUID().toString(), 1002L, 9, "[]");
        producer.send(warmup);
        assertEquals(warmup, observer.receiveAndConvert(RabbitMqConfig.SUBMIT_QUEUE, 3_000));
        assertTrue(publisher.lastCorrelation().getFuture().get(3, TimeUnit.SECONDS).isAck());
        assertNull(publisher.lastCorrelation().getReturned());
    }

    @AfterEach
    void tearDown() {
        if (scheduler != null) {
            scheduler.close();
        }
        if (listener != null) {
            listener.stop();
            listener.destroy();
        }
        if (jdbc != null) {
            jdbc.update("DELETE FROM answer");
        }
        if (redis != null) {
            redis.opsForHash().delete(AnswerSubmitSpool.PAYLOAD_KEY, submissionId);
            redis.opsForZSet().remove(AnswerSubmitSpool.SPOOL_KEY, submissionId);
            redis.opsForZSet().remove(AnswerSubmitSpool.PROCESSING_KEY, submissionId);
            redis.opsForZSet().remove(AnswerSubmitSpool.DEAD_KEY, submissionId);
        }
        if (publisherFactory != null) {
            if (proxy != null) {
                proxy.allowUpstream();
                proxy.resumeDownstream();
            }
            publisherFactory.destroy();
        }
        if (proxy != null) {
            proxy.close();
        }
        if (observerFactory != null) {
            observerFactory.destroy();
        }
        if (redisFactory != null) {
            redisFactory.destroy();
        }
    }

    @Test
    void lostPublishFramesAreSpoolledAndRecovered() throws Exception {
        proxy.dropUpstream();
        producer.send(message);

        assertTrue(proxy.droppedBytes() > 0, "测试代理必须实际丢弃上行数据");
        assertEquals(0, admin.getQueueInfo(RabbitMqConfig.SUBMIT_QUEUE).getMessageCount());
        assertStored(0);

        ThreadPoolExecutor retryExecutor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1), Thread.ofPlatform().name("mq-fault-retry-", 0).daemon().factory());
        boolean returnedDuringFault;
        String blockedAt = "";
        try {
            Future<Boolean> retry = retryExecutor.submit(() -> spool.redeliver(submissionId));
            try {
                assertFalse(retry.get(8, TimeUnit.SECONDS));
                returnedDuringFault = true;
            } catch (TimeoutException e) {
                returnedDuringFault = false;
                blockedAt = Thread.getAllStackTraces().entrySet().stream()
                        .filter(item -> item.getKey().getName().startsWith("mq-fault-retry-"))
                        .flatMap(item -> Arrays.stream(item.getValue()))
                        .filter(frame -> frame.getClassName().equals("com.rabbitmq.client.impl.ChannelN")
                                || frame.getClassName().equals(AnswerSubmitSpool.class.getName()))
                        .map(StackTraceElement::toString)
                        .collect(Collectors.joining(" -> "));
                assertNotNull(redis.opsForHash().get(AnswerSubmitSpool.PAYLOAD_KEY, submissionId));
                assertNotNull(redis.opsForZSet().score(AnswerSubmitSpool.PROCESSING_KEY, submissionId));
                String response = spoolApi.perform(get("/answer-spool").param("status", "processing"))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                assertEquals(submissionId, objectMapper.readTree(response)
                        .path("data").path("rows").get(0).path("spoolId").asText());
                // 关闭故障连接，让被卡住的 channel.open 返回并恢复暂存状态。
                proxy.disconnectAll();
                assertFalse(retry.get(10, TimeUnit.SECONDS));
            }
        } finally {
            retryExecutor.shutdownNow();
        }
        assertStored(1);

        // 只恢复网络，不主动关闭或重置生产连接。
        proxy.allowUpstream();
        assertTrue(spool.redeliver(submissionId));
        assertRecovered();
        assertTrue(returnedDuringFault, "持续上行丢包时，补投超过 8 秒仍未返回：" + blockedAt);
    }

    @Test
    void missingExchangeClosesTheChannelAndFallsBackToSpool() throws Exception {
        assertTrue(admin.deleteExchange(RabbitMqConfig.SUBMIT_EXCHANGE));
        producer.send(message);

        CorrelationData.Confirm confirm = publisher.lastCorrelation().getFuture().get(3, TimeUnit.SECONDS);
        assertFalse(confirm.isAck());
        assertTrue(confirm.getReason().contains("NOT_FOUND"));
        assertEquals(0, admin.getQueueInfo(RabbitMqConfig.SUBMIT_QUEUE).getMessageCount());
        assertStored(0);
        assertFalse(spool.redeliver(submissionId));
        assertStored(1);

        admin.declareExchange(topology.submitExchange());
        admin.declareBinding(topology.submitBinding());
        assertTrue(spool.redeliver(submissionId));
        assertRecovered();
    }

    @Test
    void unroutablePublishIsReturnedEvenWithBrokerAck() throws Exception {
        admin.removeBinding(topology.submitBinding());
        producer.send(message);

        CorrelationData firstPublish = publisher.lastCorrelation();
        assertTrue(firstPublish.getFuture().get(3, TimeUnit.SECONDS).isAck());
        assertNotNull(firstPublish.getReturned(), "broker ack 不能掩盖 mandatory 退回");
        assertEquals(312, firstPublish.getReturned().getReplyCode());
        assertEquals("NO_ROUTE", firstPublish.getReturned().getReplyText());
        assertEquals(0, admin.getQueueInfo(RabbitMqConfig.SUBMIT_QUEUE).getMessageCount());
        assertStored(0);
        assertFalse(spool.redeliver(submissionId));
        assertTrue(publisher.lastCorrelation().getFuture().get(3, TimeUnit.SECONDS).isAck());
        assertNotNull(publisher.lastCorrelation().getReturned());
        assertStored(1);

        admin.declareBinding(topology.submitBinding());
        assertTrue(spool.redeliver(submissionId));
        assertRecovered();
    }

    @Test
    void upstreamLossAutomaticallyRetriesAndPersistsOnlyOneAnswer() throws Exception {
        startConsumer(publisherFactory);
        proxy.dropUpstream();
        producer.send(message);
        assertStored(0);

        startScheduler();
        awaitFailedAutomaticRetry();
        proxy.allowUpstream();
        assertAutomaticRecoveryAndIdempotency(0);
    }

    @Test
    void unroutablePublishAutomaticallyRetriesAndPersistsOnlyOneAnswer() throws Exception {
        startConsumer(publisherFactory);
        admin.removeBinding(topology.submitBinding());
        producer.send(message);
        assertStored(0);

        startScheduler();
        awaitFailedAutomaticRetry();
        admin.declareBinding(topology.submitBinding());
        assertAutomaticRecoveryAndIdempotency(0);
    }

    @Test
    void delayedConfirmAutomaticallyRetriesAnAlreadyConsumedAnswerWithoutDuplication() throws Exception {
        // 消费端走独立连接，才能模拟消息已消费但另一条连接上的发布确认延迟。
        startConsumer(observerFactory);
        proxy.delayDownstream();
        producer.send(message);
        assertStored(0);
        await().atMost(10, TimeUnit.SECONDS).pollInterval(100, TimeUnit.MILLISECONDS)
                .until(() -> acknowledged.get() >= 1);
        assertTrue(proxy.delayedDownstreamBytes() > 0, "测试代理必须实际延迟确认数据");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM answer", Integer.class));

        CorrelationData firstPublish = publisher.lastCorrelation();
        proxy.resumeDownstream();
        assertTrue(firstPublish.getFuture().get(3, TimeUnit.SECONDS).isAck());
        startScheduler();
        assertAutomaticRecoveryAndIdempotency(1);
    }

    @Test
    void repeatedTimeoutsStillRecoverAutomatically() throws Exception {
        startConsumer(publisherFactory);
        proxy.dropUpstream();
        producer.send(message);
        assertStored(0);
        for (int attempt = 1; attempt <= 3; attempt++) {
            assertFalse(spool.redeliver(submissionId));
            // 手动补投在每次认领时重置失败计数。
            assertStored(1);
        }

        proxy.allowUpstream();
        // 缩短测试等待，不改变补投条目的失败次数或内容。
        redis.opsForZSet().add(AnswerSubmitSpool.SPOOL_KEY, submissionId, System.currentTimeMillis());
        startScheduler();
        assertAutomaticRecoveryAndIdempotency(0);
    }

    /** 启动真实消费者和 Mapper，仅把无关的报表查询依赖替换为测试对象。 */
    private void startConsumer(CachingConnectionFactory consumerFactory) throws Exception {
        int mysqlPort = Integer.parseInt(System.getProperty("mq.it.mysql.port"));
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setUrl("jdbc:mysql://127.0.0.1:" + mysqlPort
                + "/mq_fault_it?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        dataSource.setUsername(System.getProperty("mq.it.mysql.username"));
        dataSource.setPassword(System.getProperty("mq.it.mysql.password"));
        jdbc = new JdbcTemplate(dataSource);
        Path root = Path.of(System.getProperty("mq.it.projectRoot"));
        String schema = Files.readString(root.resolve("sql/survey_exam.sql"));
        int start = schema.indexOf("CREATE TABLE answer (");
        assertTrue(start >= 0, "未找到项目的 answer 表定义");
        String createTable = schema.substring(start, schema.indexOf(';', start) + 1)
                .replaceFirst("CREATE TABLE answer", "CREATE TABLE IF NOT EXISTS answer");
        jdbc.execute(createTable);
        jdbc.update("DELETE FROM answer");

        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(AnswerMapper.class);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setConfiguration(configuration);
        factory.afterPropertiesSet();
        AnswerMapper mapper = new SqlSessionTemplate(factory.getObject()).getMapper(AnswerMapper.class);
        ScopedSummaryCache cache = new ScopedSummaryCache(redis, objectMapper,
                mock(AnswerReportMapper.class), mock(QueryConcurrencyGuard.class));
        AnswerSubmitConsumer consumer = new AnswerSubmitConsumer(mapper, publisher, objectMapper, cache);

        listener = new SimpleMessageListenerContainer(consumerFactory);
        listener.setQueueNames(RabbitMqConfig.SUBMIT_QUEUE);
        listener.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        listener.setMessageListener((ChannelAwareMessageListener) (raw, channel) -> {
            Channel recordedChannel = (Channel) Proxy.newProxyInstance(Channel.class.getClassLoader(),
                    new Class<?>[]{Channel.class}, (instance, method, arguments) -> {
                        try {
                            Object result = method.invoke(channel, arguments);
                            if ("basicAck".equals(method.getName())) {
                                acknowledged.incrementAndGet();
                            } else if ("basicReject".equals(method.getName())) {
                                rejected.incrementAndGet();
                            }
                            return result;
                        } catch (InvocationTargetException e) {
                            throw e.getCause();
                        }
                    });
            AnswerSubmitMessage body = (AnswerSubmitMessage) topology.jacksonMessageConverter().fromMessage(raw);
            consumer.onMessage(body, raw, recordedChannel, raw.getMessageProperties().getDeliveryTag());
        });
        listener.afterPropertiesSet();
        listener.start();
    }

    private void startScheduler() {
        scheduler = new AnnotationConfigApplicationContext();
        scheduler.register(TestSchedulingConfiguration.class);
        scheduler.registerBean(AnswerSubmitSpool.class, () -> spool);
        scheduler.refresh();
    }

    private void awaitFailedAutomaticRetry() {
        await().atMost(15, TimeUnit.SECONDS).pollInterval(100, TimeUnit.MILLISECONDS).untilAsserted(() -> {
            Object payload = redis.opsForHash().get(AnswerSubmitSpool.PAYLOAD_KEY, submissionId);
            assertNotNull(payload);
            assertTrue(objectMapper.readTree(payload.toString()).path("failCount").asInt() >= 1);
            assertNotNull(redis.opsForZSet().score(AnswerSubmitSpool.SPOOL_KEY, submissionId));
        });
    }

    /** 自动重投后再发送同一提交编号，验证真实消费者的数据库幂等。 */
    private void assertAutomaticRecoveryAndIdempotency(int alreadyAcknowledged) throws Exception {
        await().atMost(35, TimeUnit.SECONDS).pollInterval(200, TimeUnit.MILLISECONDS).untilAsserted(() -> {
            assertTrue(acknowledged.get() >= alreadyAcknowledged + 1);
            assertEquals(0, rejected.get());
            assertNull(redis.opsForHash().get(AnswerSubmitSpool.PAYLOAD_KEY, submissionId));
            assertNull(redis.opsForZSet().score(AnswerSubmitSpool.SPOOL_KEY, submissionId));
            assertNull(redis.opsForZSet().score(AnswerSubmitSpool.PROCESSING_KEY, submissionId));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM answer", Integer.class));
        });
        producer.send(message);
        await().atMost(10, TimeUnit.SECONDS).pollInterval(100, TimeUnit.MILLISECONDS)
                .until(() -> acknowledged.get() >= alreadyAcknowledged + 2);
        assertEquals(0, rejected.get());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM answer", Integer.class));
        Map<String, Object> row = jdbc.queryForMap("SELECT id, user_id, questionnaire_id, answers FROM answer");
        assertEquals(SubmissionIdCodec.toAnswerId(submissionId), ((Number) row.get("id")).longValue());
        assertEquals(message.getUserId().longValue(), ((Number) row.get("user_id")).longValue());
        assertEquals(message.getQuestionnaireId().intValue(), ((Number) row.get("questionnaire_id")).intValue());
        assertEquals(objectMapper.readTree(message.getAnswers()), objectMapper.readTree(row.get("answers").toString()));
        assertEquals(0, admin.getQueueInfo(RabbitMqConfig.SUBMIT_QUEUE).getMessageCount());
        assertEquals(0, admin.getQueueInfo(RabbitMqConfig.RETRY_QUEUE).getMessageCount());
        assertEquals(0, admin.getQueueInfo(RabbitMqConfig.DEAD_QUEUE).getMessageCount());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    static class TestSchedulingConfiguration {
    }

    private Properties loadRabbitConfig(Path path) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new FileSystemResource(path));
        yaml.afterPropertiesSet();
        return yaml.getObject();
    }

    /** 同时核对真实 Redis 正文与管理端列表返回。 */
    private void assertStored(int failCount) throws Exception {
        Object payload = redis.opsForHash().get(AnswerSubmitSpool.PAYLOAD_KEY, submissionId);
        assertNotNull(payload);
        JsonNode entry = objectMapper.readTree(payload.toString());
        assertEquals(submissionId, entry.path("submissionId").asText());
        assertEquals(message.getUserId().longValue(), entry.path("userId").asLong());
        assertEquals(message.getQuestionnaireId().intValue(), entry.path("questionnaireId").asInt());
        assertEquals(objectMapper.readTree(message.getAnswers()),
                objectMapper.readTree(entry.path("answers").asText()));
        assertEquals(failCount, entry.path("failCount").asInt());

        String response = spoolApi.perform(get("/answer-spool").param("status", "spool"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode result = objectMapper.readTree(response);
        assertEquals(0, result.path("code").asInt());
        assertEquals(1, result.path("data").path("total").asInt());
        JsonNode row = result.path("data").path("rows").get(0);
        assertEquals(submissionId, row.path("spoolId").asText());
        assertEquals("spool", row.path("status").asText());
        assertEquals(failCount, row.path("failCount").asInt());
    }

    /** 确认重投后的原始消息、持久化标记及暂存清理。 */
    private void assertRecovered() throws Exception {
        assertTrue(publisher.lastCorrelation().getFuture().get(3, TimeUnit.SECONDS).isAck());
        assertNull(publisher.lastCorrelation().getReturned());
        Message delivered = observer.receive(RabbitMqConfig.SUBMIT_QUEUE, 3_000);
        assertNotNull(delivered);
        assertEquals(MessageDeliveryMode.PERSISTENT, delivered.getMessageProperties().getReceivedDeliveryMode());
        assertEquals(message, objectMapper.readValue(delivered.getBody(), AnswerSubmitMessage.class));
        assertNull(redis.opsForHash().get(AnswerSubmitSpool.PAYLOAD_KEY, submissionId));
        assertNull(redis.opsForZSet().score(AnswerSubmitSpool.SPOOL_KEY, submissionId));
        assertNull(redis.opsForZSet().score(AnswerSubmitSpool.PROCESSING_KEY, submissionId));
        assertNull(redis.opsForZSet().score(AnswerSubmitSpool.DEAD_KEY, submissionId));
        String response = spoolApi.perform(get("/answer-spool").param("status", "spool"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(0, objectMapper.readTree(response).path("data").path("total").asInt());
        assertFalse(spool.redeliver(submissionId));
        assertNull(observer.receive(RabbitMqConfig.SUBMIT_QUEUE));
    }

    private static final class RecordingRabbitTemplate extends RabbitTemplate {
        private final List<CorrelationData> correlations = new CopyOnWriteArrayList<>();

        private RecordingRabbitTemplate(CachingConnectionFactory factory) {
            super(factory);
        }

        @Override
        public void convertAndSend(String exchange, String routingKey, Object object, CorrelationData correlation)
                throws AmqpException {
            correlations.add(correlation);
            super.convertAndSend(exchange, routingKey, object, correlation);
        }

        private CorrelationData lastCorrelation() {
            return correlations.getLast();
        }
    }

    /** 本机双向代理，可丢弃上行数据或延迟下行确认，不影响独立观察连接。 */
    private static final class DropProxy implements AutoCloseable {
        private final ServerSocket listener;
        private final ThreadPoolExecutor executor = new ThreadPoolExecutor(0, 16, 30, TimeUnit.SECONDS,
                new SynchronousQueue<>(), Thread.ofPlatform().name("mq-fault-proxy-", 0).daemon().factory());
        private final List<Socket> sockets = new CopyOnWriteArrayList<>();
        private final AtomicBoolean drop = new AtomicBoolean();
        private final AtomicBoolean delayDownstream = new AtomicBoolean();
        private final Object downstreamMonitor = new Object();
        private final AtomicLong droppedBytes = new AtomicLong();
        private final AtomicLong delayedDownstreamBytes = new AtomicLong();

        private DropProxy(int targetPort) throws IOException {
            listener = new ServerSocket();
            listener.bind(new InetSocketAddress("127.0.0.1", 0));
            executor.execute(() -> {
                while (!listener.isClosed()) {
                    try {
                        Socket client = listener.accept();
                        Socket server = new Socket("127.0.0.1", targetPort);
                        sockets.add(client);
                        sockets.add(server);
                        executor.execute(() -> forward(client, server, true));
                        executor.execute(() -> forward(server, client, false));
                    } catch (IOException e) {
                        if (!listener.isClosed()) {
                            throw new IllegalStateException("测试代理连接失败", e);
                        }
                    }
                }
            });
        }

        private int port() {
            return listener.getLocalPort();
        }

        private void dropUpstream() {
            drop.set(true);
        }

        private void allowUpstream() {
            drop.set(false);
        }

        private long droppedBytes() {
            return droppedBytes.get();
        }

        private void delayDownstream() {
            delayDownstream.set(true);
        }

        private void resumeDownstream() {
            synchronized (downstreamMonitor) {
                delayDownstream.set(false);
                downstreamMonitor.notifyAll();
            }
        }

        private long delayedDownstreamBytes() {
            return delayedDownstreamBytes.get();
        }

        private void forward(Socket source, Socket destination, boolean upstream) {
            try (InputStream input = source.getInputStream(); OutputStream output = destination.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int size;
                while ((size = input.read(buffer)) >= 0) {
                    if (upstream && drop.get()) {
                        droppedBytes.addAndGet(size);
                    } else {
                        if (!upstream && delayDownstream.get()) {
                            delayedDownstreamBytes.addAndGet(size);
                            synchronized (downstreamMonitor) {
                                while (delayDownstream.get()) {
                                    downstreamMonitor.wait();
                                }
                            }
                        }
                        output.write(buffer, 0, size);
                        output.flush();
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException ignored) {
                // 故障注入和测试结束都会主动关闭连接。
            } finally {
                closeSocket(source);
                closeSocket(destination);
            }
        }

        private void disconnectAll() {
            sockets.forEach(this::closeSocket);
            sockets.clear();
        }

        private void closeSocket(Socket socket) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // 关闭连接时保留测试的原始失败结果。
            }
        }

        @Override
        public void close() {
            try {
                listener.close();
            } catch (IOException ignored) {
                // 关闭连接时保留测试的原始失败结果。
            }
            disconnectAll();
            executor.shutdownNow();
        }
    }
}
