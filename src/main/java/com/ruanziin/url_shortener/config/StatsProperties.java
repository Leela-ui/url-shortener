package com.ruanziin.url_shortener.config;


import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.stats")
@Validated
public class StatsProperties {

    @NotBlank
    private String redisPrefix = "url:stats:";

    @Min(10000)
    private long flushDelayMs = 60000;

    public String getRedisPrefix() {
        return redisPrefix;
    }
    public void setRedisPrefix(String redisPrefix) {
        this.redisPrefix = redisPrefix;
    }

    public long getFlushDelayMs() {
        return flushDelayMs;
    }
    public void setFlushDelayMs(long flushDelayMs) {
        this.flushDelayMs = flushDelayMs;
    }
}
