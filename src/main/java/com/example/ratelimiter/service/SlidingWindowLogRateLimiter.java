package com.example.ratelimiter.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

@Service
public class SlidingWindowLogRateLimiter {

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> rateLimitScript;

    // Default configuration: 5 requests per 10 seconds for easy testing
    private final int maxRequests = 5;
    private final long windowSizeInMillis = 10_000;

    public SlidingWindowLogRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;

        // Lua script to atomically manage the sliding window log
        String script = "local key = KEYS[1]\n" +
                        "local maxRequests = tonumber(ARGV[1])\n" +
                        "local windowSizeInMillis = tonumber(ARGV[2])\n" +
                        "local currentTime = tonumber(ARGV[3])\n" +
                        "local uuid = ARGV[4]\n" +
                        "local windowStart = currentTime - windowSizeInMillis\n" +
                        "redis.call('ZREMRANGEBYSCORE', key, '-inf', windowStart)\n" +
                        "local currentRequests = redis.call('ZCARD', key)\n" +
                        "if currentRequests < maxRequests then\n" +
                        "    redis.call('ZADD', key, currentTime, uuid)\n" +
                        "    redis.call('PEXPIRE', key, windowSizeInMillis)\n" +
                        "    return 1\n" +
                        "else\n" +
                        "    return 0\n" +
                        "end";

        this.rateLimitScript = new DefaultRedisScript<>(script, Long.class);
    }

    /**
     * Checks if a request from the given client ID is allowed under the rate limits.
     * Use Redis for atomicity across distributed systems.
     *
     * @param clientId A unique identifier for the client, e.g., IP address
     * @return true if allowed, false if rejected due to rate limits
     */
    public boolean isAllowed(String clientId) {
        long currentTime = System.currentTimeMillis();
        String uuid = UUID.randomUUID().toString();
        String key = "rate_limit:" + clientId;

        Long result = redisTemplate.execute(
                rateLimitScript,
                Collections.singletonList(key),
                String.valueOf(maxRequests),
                String.valueOf(windowSizeInMillis),
                String.valueOf(currentTime),
                uuid
        );

        return result != null && result == 1L;
    }
}
