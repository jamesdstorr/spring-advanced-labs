package dev.jstorr.labs.concurrency.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@Configuration
@EnableAsync
public class ThreadConfig {

    @Bean(name = "boundedPool")
    public AsyncTaskExecutor boundedPool() {
        // Bounded platform-thread pool for backpressure
        ThreadPoolTaskExecutor exec = new ThreadPoolTaskExecutor();
        exec.setCorePoolSize(8);
        exec.setMaxPoolSize(16);
        exec.setQueueCapacity(100);
        exec.setThreadNamePrefix("bounded-");
        exec.initialize();
        return exec;
    }

    @Bean(name = "vthreads")
    public Executor virtualThreadExecutor() {
        // Lightweight threads: 10k+ tasks without sweating
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
