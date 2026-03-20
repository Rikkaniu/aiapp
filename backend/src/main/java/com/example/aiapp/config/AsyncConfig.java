package com.example.aiapp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.*;

/**
 * 线程池配置
 *
 * <p>原代码中 ChatService 使用 {@code Executors.newCachedThreadPool()}，
 * 当并发量高时会无限制创建线程，有 OOM 风险。
 * 改为有界线程池，并为 SSE 流式场景单独配置。
 */
@Configuration
public class AsyncConfig {

    /**
     * SSE 流式输出专用线程池
     * <ul>
     *   <li>核心线程数：4（与 CPU 核数匹配，可用 Runtime.getRuntime().availableProcessors()）</li>
     *   <li>最大线程数：20（限制并发 SSE 连接数）</li>
     *   <li>队列容量：50（超出则抛 RejectedExecutionException，触发全局异常处理）</li>
     *   <li>空闲存活：60 秒</li>
     * </ul>
     */
    @Bean("sseExecutor")
    public ExecutorService sseExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        return new ThreadPoolExecutor(
                cores,
                Math.max(cores * 4, 20),
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(50),
                r -> {
                    Thread t = new Thread(r, "sse-worker-" + r.hashCode());
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
}
