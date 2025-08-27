package dev.jstorr.labs.concurrency.domain.service;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Service
public class IoBoundService {
    private final RestClient blockingClient =
            RestClient.builder().baseUrl("https://httpbin.org").build();

    private final WebClient webClient;

    public IoBoundService(WebClient fastFailingClient) {
        this.webClient = fastFailingClient.mutate().baseUrl("https://httpbin.org").build();
    }

    // Blocking call (good fit for virtual threads)
    public String fetchBlocking(int delayMs) {
        ResponseEntity<String> resp =
                blockingClient.get().uri("/delay/{sec}", delayMs / 1000).retrieve().toEntity(String.class);
        return resp.getBody();
    }

    // Reactive call (no threads blocked while waiting)
    public Mono<String> fetchReactive(int delayMs) {
        return webClient.get().uri("/delay/{sec}", delayMs / 1000)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMillis(800)); // force timeout learning
    }
}
