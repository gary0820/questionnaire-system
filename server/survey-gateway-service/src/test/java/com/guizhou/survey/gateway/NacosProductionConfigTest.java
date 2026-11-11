package com.guizhou.survey.gateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 仅解析真实 YAML，不连接 Nacos，验证 prod 不继承本地默认凭据或要求缺失的密码。 */
class NacosProductionConfigTest {

    @ParameterizedTest
    @ValueSource(strings = {"gateway", "auth", "question", "exam", "report"})
    void productionDefaultsToNoCredentials(String service) throws IOException {
        var environment = environment(service, true);
        for (String prefix : prefixes(service)) {
            assertEquals("", environment.getRequiredProperty(prefix + ".username"), prefix);
            assertEquals("", environment.getRequiredProperty(prefix + ".password"), prefix);
            assertEquals("survey-prod", environment.getRequiredProperty(prefix + ".namespace"), prefix);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"gateway", "auth", "question", "exam", "report"})
    void explicitCredentialsAndNamespaceRemainConfigurable(String service) throws IOException {
        var environment = environment(service, true)
                .withProperty("NACOS_USERNAME", "test-user")
                .withProperty("NACOS_PASSWORD", "test-only-password")
                .withProperty("NACOS_NAMESPACE", "custom-namespace-id");
        for (String prefix : prefixes(service)) {
            assertEquals("test-user", environment.getRequiredProperty(prefix + ".username"), prefix);
            assertEquals("test-only-password", environment.getRequiredProperty(prefix + ".password"), prefix);
            assertEquals("custom-namespace-id", environment.getRequiredProperty(prefix + ".namespace"), prefix);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"gateway", "auth", "question", "exam", "report"})
    void localDefaultsAreNotChanged(String service) throws IOException {
        var environment = environment(service, false);
        assertEquals("dev", environment.getRequiredProperty("spring.profiles.active"));
        for (String prefix : prefixes(service)) {
            assertEquals("nacos", environment.getRequiredProperty(prefix + ".username"), prefix);
            assertEquals("survey-dev", environment.getRequiredProperty(prefix + ".namespace"), prefix);
        }
    }

    @Test
    void explicitProductionProfileAndAddressStillSelectCloudSettings() throws IOException {
        var environment = environment("question", true)
                .withProperty("SPRING_PROFILES_ACTIVE", "prod")
                .withProperty("NACOS_ADDR", "mse-test.internal:8848");
        assertEquals("prod", environment.getRequiredProperty("spring.profiles.active"));
        assertEquals("mse-test.internal:8848",
                environment.getRequiredProperty("spring.cloud.nacos.config.server-addr"));
        assertEquals("mse-test.internal:8848",
                environment.getRequiredProperty("spring.cloud.nacos.discovery.server-addr"));
    }

    private List<String> prefixes(String service) {
        var common = List.of("spring.cloud.nacos.discovery", "spring.cloud.nacos.config");
        if ("gateway".equals(service)) {
            return List.of(common.get(0), common.get(1),
                    "spring.cloud.sentinel.datasource.gw-flow.nacos",
                    "spring.cloud.sentinel.datasource.degrade.nacos");
        }
        if ("auth".equals(service)) {
            return List.of(common.get(0), common.get(1),
                    "spring.cloud.sentinel.datasource.flow.nacos",
                    "spring.cloud.sentinel.datasource.degrade.nacos");
        }
        return common;
    }

    private MockEnvironment environment(String service, boolean production) throws IOException {
        Path server = serverDirectory();
        String module = "survey-" + service + "-service";
        Path resources = "gateway".equals(service)
                ? server.resolve(module).resolve("src/main/resources")
                : server.resolve(module).resolve(module + "-server").resolve("src/main/resources");
        var environment = new MockEnvironment();
        var loader = new YamlPropertySourceLoader();
        if (production) {
            for (var source : loader.load("production", new FileSystemResource(resources.resolve("application-prod.yml")))) {
                environment.getPropertySources().addLast(source);
            }
        }
        for (var source : loader.load("base", new FileSystemResource(resources.resolve("application.yml")))) {
            environment.getPropertySources().addLast(source);
        }
        return environment;
    }

    private Path serverDirectory() {
        for (Path current = Path.of("").toAbsolutePath(); current != null; current = current.getParent()) {
            if (Files.exists(current.resolve("survey-gateway-service/pom.xml"))) {
                return current;
            }
            if (Files.exists(current.resolve("server/survey-gateway-service/pom.xml"))) {
                return current.resolve("server");
            }
        }
        throw new IllegalStateException("找不到后端模块目录");
    }
}
