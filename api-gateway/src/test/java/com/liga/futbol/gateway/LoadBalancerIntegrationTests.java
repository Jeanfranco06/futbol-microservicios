package com.liga.futbol.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** Gateway y LoadBalancer reales; dos servidores HTTP locales simulan las instancias. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.cloud.discovery.reactive.enabled=false",
        "spring.cloud.loadbalancer.cache.enabled=false",
        "spring.cloud.loadbalancer.retry.enabled=false",
        "spring.cloud.gateway.routes[0].id=equipos-test",
        "spring.cloud.gateway.routes[0].uri=lb://equipo-service",
        "spring.cloud.gateway.routes[0].predicates[0]=Path=/api/equipos/**"
})
class LoadBalancerIntegrationTests {
    private static final HttpServer FIRST = backend("A");
    private static final HttpServer SECOND = backend("B");

    @LocalServerPort
    private int gatewayPort;

    @MockitoBean
    private DiscoveryClient discoveryClient;

    @Test
    void alternaInstanciasYContinuaConUnaTrasRetirarlaDelRegistro() throws Exception {
        ServiceInstance first = instance("A", FIRST);
        ServiceInstance second = instance("B", SECOND);
        AtomicReference<List<ServiceInstance>> registry = new AtomicReference<>(List.of(first, second));
        when(discoveryClient.getInstances("equipo-service")).thenAnswer(call -> registry.get());
        when(discoveryClient.getServices()).thenReturn(List.of("equipo-service"));

        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        List<String> responses = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            HttpResponse<String> response = request(client);
            assertThat(response.statusCode()).isEqualTo(200);
            responses.add(response.body());
        }
        assertThat(responses.stream().filter("A"::equals).count()).isEqualTo(10);
        assertThat(responses.stream().filter("B"::equals).count()).isEqualTo(10);
        for (int i = 1; i < responses.size(); i++) {
            assertThat(responses.get(i)).isNotEqualTo(responses.get(i - 1));
        }

        // Simula la vista de Eureka una vez propagada la baja. No promete failover instantaneo.
        registry.set(List.of(first));
        SECOND.stop(0);
        for (int i = 0; i < 6; i++) {
            HttpResponse<String> response = request(client);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEqualTo("A");
        }
        registry.set(List.of());
        assertThat(request(client).statusCode()).isEqualTo(503);
    }

    private HttpResponse<String> request(HttpClient client) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + gatewayPort + "/api/equipos/info"))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static ServiceInstance instance(String id, HttpServer server) {
        return new DefaultServiceInstance(id, "equipo-service", "127.0.0.1", server.getAddress().getPort(), false);
    }

    private static HttpServer backend(String id) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/equipos/info", exchange -> {
                byte[] body = id.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) { output.write(body); }
            });
            server.start();
            return server;
        } catch (IOException ex) { throw new IllegalStateException(ex); }
    }

    @AfterAll
    static void closeBackends() {
        FIRST.stop(0);
        SECOND.stop(0);
    }
}
