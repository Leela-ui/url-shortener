package com.ruanziin.url_shortener.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.redirect")
@Validated
public class RedirectProperties {

    @NotBlank
    private String baseUrl = "http://localhost:8080";

    @NotBlank
    private String cachePrefix = "url:redirect:";

    @Min(60)
    private long cacheTtlSeconds = 86400;

    @Min(1)
    private long linkTtlDays = 30;

    public String getBaseUrl() {
        return baseUrl;
    }
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getCachePrefix() {
        return cachePrefix;
    }
    public void setCachePrefix(String cachePrefix) {
        this.cachePrefix = cachePrefix;
    }

    public long getCacheTtlSeconds() {
        return cacheTtlSeconds;
    }
    public void setCacheTtlSeconds(long cacheTtlSeconds) {
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    public long getLinkTtlDays() {
        return linkTtlDays;
    }
    public void setLinkTtlDays(long linkTtlDays) {
        this.linkTtlDays = linkTtlDays;
    }
}
