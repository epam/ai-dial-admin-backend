package com.epam.aidial.cfg.web.security;

import com.epam.aidial.cfg.configuration.JsonMapperConfiguration;
import com.epam.aidial.cfg.configuration.RestTemplateConfig;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ManagementSecurityConfigurationTest {

    @Nested
    @TestPropertySource(properties = {
            "config.rest.security.mode=oidc",
            "providers.test.issuer=https://test.example/issuer",
            "providers.test.jwk-set-uri=https://test.example/keys",
            "providers.test.audiences=test",
            "providers.test.role-claims=roles",
    })
    class OidcMode extends SecuredModeTest {
    }

    @Nested
    @TestPropertySource(properties = "config.rest.security.mode=basic")
    class BasicMode extends SecuredModeTest {
    }

    @SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "management.server.port=0")
    abstract static class SecuredModeTest {
        @LocalServerPort
        private int serverPort;
        @LocalManagementPort
        private int managementPort;

        @Test
        void permitsAnonymousMetricsOnlyOnManagementPort() throws Exception {
            var response = get(managementPort, "/actuator/prometheus");
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).contains("jvm_memory_used_bytes");
            assertThat(request(managementPort, "/actuator/prometheus", "HEAD").statusCode()).isEqualTo(200);
            assertThat(get(serverPort, "/actuator/prometheus").statusCode()).isEqualTo(401);
        }

        @Test
        void deniesOtherMethodsOnMetricsEndpoint() throws Exception {
            assertThat(request(managementPort, "/actuator/prometheus", "OPTIONS").statusCode()).isIn(401, 403);
            assertThat(request(managementPort, "/actuator/prometheus", "POST").statusCode()).isIn(401, 403);
        }

        @Test
        void keepsOtherEndpointsProtected() throws Exception {
            assertThat(get(managementPort, "/actuator/health").statusCode()).isEqualTo(401);
            assertThat(get(managementPort, "/actuator").statusCode()).isEqualTo(401);
            assertThat(get(serverPort, "/api/v1/adapters").statusCode()).isEqualTo(401);
        }
    }

    @Nested
    @TestPropertySource(properties = "config.rest.security.mode=basic")
    class BasicSharedPort extends SharedPortTest {
    }

    @Nested
    @TestPropertySource(properties = {
            "config.rest.security.mode=oidc",
            "providers.test.issuer=https://test.example/issuer",
            "providers.test.jwk-set-uri=https://test.example/keys",
            "providers.test.audiences=test",
            "providers.test.role-claims=roles",
    })
    class OidcSharedPort extends SharedPortTest {
    }

    @SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "management.server.port=")
    abstract static class SharedPortTest {
        @LocalServerPort
        private int serverPort;

        @Test
        void keepsMetricsProtectedOnSharedPort() throws Exception {
            assertThat(get(serverPort, "/actuator/prometheus").statusCode()).isEqualTo(401);
        }
    }

    @Nested
    @SpringBootTest(classes = TestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = {"config.rest.security.mode=none", "management.server.port=0"})
    class NoSecurity {
        @LocalManagementPort
        private int managementPort;

        @Test
        void keepsActuatorEndpointsPublic() throws Exception {
            assertThat(get(managementPort, "/actuator/prometheus").statusCode()).isEqualTo(200);
            assertThat(get(managementPort, "/actuator/health").statusCode()).isEqualTo(200);
        }
    }

    private static HttpResponse<String> get(int port, String path) throws Exception {
        return request(port, path, "GET");
    }

    private static HttpResponse<String> request(int port, String path, String method) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody()).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    // Not a configuration class, so unrelated component scans do not pick it up.
    @EnableAutoConfiguration(excludeName = {
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
            "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration",
    })
    @ComponentScan(basePackageClasses = SecurityPackage.class)
    @Import({JsonMapperConfiguration.class, RestTemplateConfig.class})
    static class TestApplication {
    }
}
