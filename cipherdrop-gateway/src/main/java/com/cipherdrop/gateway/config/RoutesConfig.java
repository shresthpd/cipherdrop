package com.cipherdrop.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import java.util.Optional;

/**
 * Gateway routing, defined in Java for version stability.
 *
 * <ul>
 *   <li><b>transfer-api</b> &rarr; {@code /api/v1/**}, rate limited per client IP.</li>
 *   <li><b>transfer-ui</b> &rarr; the static web client assets.</li>
 * </ul>
 *
 * Anything not matched here (e.g. {@code /auth/dev-token}) is handled by the
 * gateway's own controllers. The Metadata Service is intentionally unrouted.
 */
@Configuration
public class RoutesConfig {

    /** Token bucket: 20 requests/sec sustained, bursts up to 40. */
    @Bean
    public RedisRateLimiter redisRateLimiter() {
        return new RedisRateLimiter(20, 40);
    }

    /** Rate-limit key: the caller's IP address. */
    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> Mono.just(
                Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                        .map(addr -> addr.getAddress().getHostAddress())
                        .orElse("unknown"));
    }

    @Bean
    public RouteLocator routes(RouteLocatorBuilder builder,
                               RedisRateLimiter redisRateLimiter,
                               KeyResolver ipKeyResolver,
                               @Value("${cipherdrop.transfer.uri}") String transferUri,
                               @Value("${cipherdrop.auth.uri}") String authUri) {
        return builder.routes()
                .route("auth", r -> r
                        .path("/auth/**")
                        .filters(f -> f.requestRateLimiter(c -> c
                                .setRateLimiter(redisRateLimiter)
                                .setKeyResolver(ipKeyResolver)))
                        .uri(authUri))
                .route("transfer-api", r -> r
                        .path("/api/v1/**")
                        .filters(f -> f.requestRateLimiter(c -> c
                                .setRateLimiter(redisRateLimiter)
                                .setKeyResolver(ipKeyResolver)))
                        .uri(transferUri))
                .route("transfer-ui", r -> r
                        .path("/", "/index.html", "/download.html", "/cipherdrop.js", "/vendor/**")
                        .uri(transferUri))
                // Discovery-based alternative once Eureka is relied upon:
                //   .uri("lb://transfer-service")
                .build();
    }
}
