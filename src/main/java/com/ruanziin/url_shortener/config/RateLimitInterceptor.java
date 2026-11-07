package com.ruanziin.url_shortener.config;

import com.ruanziin.url_shortener.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);
    private final StringRedisTemplate redisTemplate;
    private final RateLimitProperties properties;

    public RateLimitInterceptor(StringRedisTemplate redisTemplate, RateLimitProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!properties.isEnabled()) {
            return true;
        }

        String ip = extractIp(request);
        String redisKey = properties.getRedisPrefix() + ip;
        long now = Instant.now().toEpochMilli();
        long windowStart = now - (properties.getWindowSeconds() * 1000);

        ZSetOperations<String, String> zSet = redisTemplate.opsForZSet();

        zSet.removeRangeByScore(redisKey, 0, windowStart);
        zSet.add(redisKey, String.valueOf(now), now);

        redisTemplate.expire(redisKey, properties.getWindowSeconds() * 2, TimeUnit.SECONDS);

        Long count = zSet.zCard(redisKey);
        long requestCount = count != null ? count : 0;

        log.debug("Rate limit — IP: {}, requisições na janela: {}/{}", ip, requestCount, properties.getMaxRequests());

        if (requestCount > properties.getMaxRequests()) {
            long oldestTimestamp = getOldestTimestamp(zSet, redisKey);
            long retryAfter = properties.getWindowSeconds() - ((now - oldestTimestamp) / 1000);

            throw new TooManyRequestsException(Math.max(retryAfter, 1));
        }

        return true;

    }

    private String extractIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private long getOldestTimestamp(ZSetOperations<String, String> zSet, String redisKey) {
        var oldest = zSet.rangeWithScores(redisKey, 0, 0);
        if (oldest == null || oldest.isEmpty()) {
            return Instant.now().toEpochMilli();
        }
        Double score = oldest.iterator().next().getScore();
        return score != null ? score.longValue() : Instant.now().toEpochMilli();
    }
}
