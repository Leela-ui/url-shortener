package com.ruanziin.url_shortener.service;

import com.ruanziin.url_shortener.config.RedirectProperties;
import com.ruanziin.url_shortener.domain.ShortUrl;
import com.ruanziin.url_shortener.dto.*;
import com.ruanziin.url_shortener.exception.UrlExpiredException;
import com.ruanziin.url_shortener.exception.UrlNotFoundException;
import com.ruanziin.url_shortener.keygen.KeyPoolService;
import com.ruanziin.url_shortener.repository.ShortUrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class UrlShortenerServiceImpl implements UrlShortenerService {

    private static final Logger log = LoggerFactory.getLogger(UrlShortenerServiceImpl.class);

    private final ShortUrlRepository repository;
    private final KeyPoolService keyPoolService;
    private final StringRedisTemplate redisTemplate;
    private final RedirectProperties redirectProperties;
    private final StatsService statsService;

    public UrlShortenerServiceImpl(ShortUrlRepository repository,
                                   KeyPoolService keyPoolService,
                                   StringRedisTemplate redisTemplate,
                                   RedirectProperties redirectProperties,
                                   StatsService statsService) {
        this.repository = repository;
        this.keyPoolService = keyPoolService;
        this.redisTemplate = redisTemplate;
        this.redirectProperties = redirectProperties;
        this.statsService = statsService;
    }

    @Override
    @Transactional
    public ShortUrlResponse shorten(CreateUrlRequest request) {
        Optional<ShortUrl> existing = repository.findByOriginalUrl(request.originalUrl());
        if (existing.isPresent()) {
            log.info("URL já existe. Retornando chave existente: {}", existing.get().getShortKey());
            return toResponse(existing.get());
        }

        String shortKey = keyPoolService.acquireKey();
        ShortUrl shortUrl = new ShortUrl(shortKey, request.originalUrl());
        shortUrl.setExpiresAt(OffsetDateTime.now()
                .plusDays(redirectProperties.getLinkTtlDays()));

        repository.save(shortUrl);
        log.info("Nova URL encurtada. Chave: {} → {}", shortKey, request.originalUrl());
        return toResponse(shortUrl);
    }

    @Override
    @Transactional(readOnly = true)
    public String resolveKey(String shortKey) {
        String cacheKey = redirectProperties.getCachePrefix() + shortKey;

        String cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("Cache hit para chave: {}", shortKey);
            statsService.recordClick(shortKey);
            return cached;
        }

        log.debug("Cache miss para chave: {}. Buscando no Postgres.", shortKey);
        ShortUrl shortUrl = repository.findByShortKey(shortKey)
                .orElseThrow(() -> new UrlNotFoundException(shortKey));

        if (shortUrl.getExpiresAt() != null && shortUrl.getExpiresAt().isBefore(OffsetDateTime.now())) {
            throw new UrlExpiredException(shortKey);
        }

        redisTemplate.opsForValue().set(
                cacheKey,
                shortUrl.getOriginalUrl(),
                Duration.ofSeconds(redirectProperties.getCacheTtlSeconds())
        );

        statsService.recordClick(shortKey);
        return shortUrl.getOriginalUrl();
    }

    private ShortUrlResponse toResponse(ShortUrl shortUrl) {
        String shortUrl_ = redirectProperties.getBaseUrl() + "/" + shortUrl.getShortKey();
        return new ShortUrlResponse(
                shortUrl.getShortKey(),
                shortUrl_,
                shortUrl.getOriginalUrl(),
                shortUrl.getCreatedAt(),
                shortUrl.getExpiresAt()
        );
    }

    @Override
    @Transactional
    public void delete(String shortKey) {
        ShortUrl shortUrl = repository.findByShortKey(shortKey)
                .orElseThrow(() -> new UrlNotFoundException(shortKey));

        repository.delete(shortUrl);

        String cacheKey = redirectProperties.getCachePrefix() + shortKey;
        redisTemplate.delete(cacheKey);

        log.info("URL deletada. Chave: {}", shortKey);
    }

    @Override
    @Transactional(readOnly = true)
    public ShortUrlStatsResponse getStats(String shortKey) {
        return statsService.getStats(shortKey);
    }

    @Override
    @Transactional(readOnly = true)
    public UrlPageResponse listAll(Pageable pageable) {
        Page<ShortUrl> page = repository.findAll(pageable);

        List<UrlSummaryResponse> content = page.getContent()
                .stream()
                .map(this::toSummaryResponse)
                .toList();

        return new UrlPageResponse(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    private UrlSummaryResponse toSummaryResponse(ShortUrl shortUrl) {
        String shortUrlStr = redirectProperties.getBaseUrl() + "/" + shortUrl.getShortKey();
        String redisKey = "url:stats:" + shortUrl.getShortKey();
        String pending = redisTemplate.opsForValue().get(redisKey);
        long pendingClicks = pending != null ? Long.parseLong(pending) : 0L;

        return new UrlSummaryResponse(
                shortUrl.getShortKey(),
                shortUrlStr,
                shortUrl.getOriginalUrl(),
                shortUrl.getClickCount() + pendingClicks,
                shortUrl.getCreatedAt(),
                shortUrl.getExpiresAt()
        );
    }
}
