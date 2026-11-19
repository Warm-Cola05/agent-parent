package com.szb.agent.admin.common.util;

import com.szb.agent.admin.util.ReactiveStreamUtils;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 响应式高可用流与重试测试
 */
class ReactiveStreamUtilsTest {

    @Test
    void testAttachKeepAlivePing_normalStreamWithoutDelay() {
        Flux<String> source = Flux.just("hello", "world");
        Flux<String> stream = ReactiveStreamUtils.attachKeepAlivePing(
                source,
                Duration.ofMillis(50),
                () -> "ping"
        );

        List<String> results = stream.collectList().block(Duration.ofSeconds(2));
        assertNotNull(results);
        assertEquals(List.of("hello", "world"), results);
    }

    @Test
    void testAttachKeepAlivePing_withIntervalPing() {
        Flux<String> source = Flux.concat(
                Flux.just("msg1"),
                Mono.delay(Duration.ofMillis(120)).map(i -> "msg2")
        );

        Flux<String> stream = ReactiveStreamUtils.attachKeepAlivePing(
                source,
                Duration.ofMillis(40),
                () -> "ping"
        );

        List<String> results = stream.collectList().block(Duration.ofSeconds(2));
        assertNotNull(results);
        assertTrue(results.contains("ping"), "应该包含心跳 ping 数据包");
        assertTrue(results.contains("msg1"));
        assertTrue(results.contains("msg2"));
    }

    @Test
    void testExecuteWithRetry_successOnSecondAttempt() {
        AtomicInteger counter = new AtomicInteger(0);

        Mono<String> call = Mono.defer(() -> {
            int attempt = counter.incrementAndGet();
            if (attempt == 1) {
                return Mono.error(WebClientResponseException.create(
                        429, "Too Many Requests", null, null, null));
            }
            return Mono.just("success");
        });

        Mono<String> retried = ReactiveStreamUtils.executeWithRetry(call);
        String result = retried.block(Duration.ofSeconds(5));

        assertEquals("success", result);
        assertEquals(2, counter.get());
    }

    @Test
    void testExecuteWithRetry_failOn400WithoutRetry() {
        AtomicInteger counter = new AtomicInteger(0);

        Mono<String> call = Mono.defer(() -> {
            counter.incrementAndGet();
            return Mono.error(WebClientResponseException.create(
                    400, "Bad Request", null, null, null));
        });

        Mono<String> retried = ReactiveStreamUtils.executeWithRetry(call);

        assertThrows(WebClientResponseException.class, () -> retried.block(Duration.ofSeconds(2)));
        assertEquals(1, counter.get());
    }
}
