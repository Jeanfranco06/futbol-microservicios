package com.liga.futbol.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import static org.springframework.web.reactive.function.server.RequestPredicates.GET;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;
import static org.springframework.web.reactive.function.server.ServerResponse.ok;

@Configuration
public class StaticFrontendRouter {

    @Bean
    public RouterFunction<ServerResponse> frontendRouter(
            @Value("classpath:/static/index.html") final Resource indexHtml,
            @Value("classpath:/static/admin.html") final Resource adminHtml) {
        return route(GET("/"), request -> ok()
                        .contentType(MediaType.TEXT_HTML)
                        .bodyValue(indexHtml))
                .andRoute(GET("/admin"), request -> ok()
                        .contentType(MediaType.TEXT_HTML)
                        .bodyValue(adminHtml));
    }
}
