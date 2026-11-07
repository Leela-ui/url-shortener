package com.ruanziin.url_shortener.dto;

import java.time.OffsetDateTime;

public record ShortUrlStatsResponse(
        String shortKey,
        String shortUrl,
        String originalUrl,
        Long clickCount,
        OffsetDateTime createdAt,
        OffsetDateTime expiresAt
) {}
