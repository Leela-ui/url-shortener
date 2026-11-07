package com.ruanziin.url_shortener.keygen;


import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.key-pool")
@Validated
public class KeyPoolProperties {

    @NotBlank
    private String redisKey = "url:key:pool";

    @Min(1)
    private int minThreshold = 100;

    @Min(1)
    private int batchSize = 200;

    @Min(4)
    private int keyLength = 7;

    @Min(0)
    private long initialDelayMs = 0;

    @Min(1000)
    private long refillDelayMs = 30000;

    public String getRedisKey() {
        return redisKey;
    }
    public void setRedisKey(String redisKey) {
        this.redisKey = redisKey;
    }

    public int getMinThreshold() {
        return minThreshold;
    }
    public void setMinThreshold(int minThreshold) {
        this.minThreshold = minThreshold;
    }

    public int getBatchSize() {
        return batchSize;
    }
    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public int getKeyLength() {
        return keyLength;
    }
    public void setKeyLength(int keyLength) {
        this.keyLength = keyLength;
    }

    public long getInitialDelayMs() {
        return initialDelayMs;
    }
    public void setInitialDelayMs(long initialDelayMs) {
        this.initialDelayMs = initialDelayMs;
    }

    public long getRefillDelayMs() {
        return refillDelayMs;
    }
    public void setRefillDelayMs(long refillDelayMs) {
        this.refillDelayMs = refillDelayMs;
    }
}
