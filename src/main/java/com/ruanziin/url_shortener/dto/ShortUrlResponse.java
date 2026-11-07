package com.ruanziin.url_shortener.dto;

import java.time.OffsetDateTime;

public record ShortUrlResponse(
        String shortKey,
        String shortUrl,
        String originalUrl,
        OffsetDateTime createdAt,
        OffsetDateTime expiresAt
) {}
