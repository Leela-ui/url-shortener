package com.ruanziin.url_shortener.service;

import com.ruanziin.url_shortener.config.RedirectProperties;
import com.ruanziin.url_shortener.config.StatsProperties;
import com.ruanziin.url_shortener.domain.ShortUrl;
import com.ruanziin.url_shortener.dto.ShortUrlStatsResponse;
import com.ruanziin.url_shortener.exception.UrlNotFoundException;
import com.ruanziin.url_shortener.repository.ShortUrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class StatsServiceImpl implements StatsService {

    private static final Logger log = LoggerFactory.getLogger(StatsServiceImpl.class);

    private final StringRedisTemplate redisTemplate;
    private final ShortUrlRepository repository;
    private final StatsProperties statsProperties;
    private final RedirectProperties redirectProperties;

    public StatsServiceImpl(StringRedisTemplate redisTemplate,
                            ShortUrlRepository repository,
                            StatsProperties statsProperties,
                            RedirectProperties redirectProperties) {
        this.redisTemplate = redisTemplate;
        this.repository = repository;
        this.statsProperties = statsProperties;
        this.redirectProperties = redirectProperties;
    }

    @Override
    public void recordClick(String shortKey) {
        try {
            redisTemplate.opsForValue()
                    .increment(statsProperties.getRedisPrefix() + shortKey);
        } catch (Exception e) {
            log.error("Erro ao registrar clique no Redis para chave: {}", shortKey, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ShortUrlStatsResponse getStats(String shortKey) {
        ShortUrl shortUrl = repository.findByShortKey(shortKey)
                .orElseThrow(() -> new UrlNotFoundException(shortKey));

        String redisKey = statsProperties.getRedisPrefix() + shortKey;
        String pendingStr = redisTemplate.opsForValue().get(redisKey);
        long pendingClicks = pendingStr != null ? Long.parseLong(pendingStr) : 0L;

        long totalClicks = shortUrl.getClickCount() + pendingClicks;

        String shortUrlStr = redirectProperties.getBaseUrl()
                + "/" + shortUrl.getShortKey();

        return new ShortUrlStatsResponse(
                shortUrl.getShortKey(),
                shortUrlStr,
                shortUrl.getOriginalUrl(),
                totalClicks,
                shortUrl.getCreatedAt(),
                shortUrl.getExpiresAt()
        );
    }

    @Scheduled(fixedDelayString = "${app.stats.flush-delay-ms}",
               initialDelayString = "${app.stats.flush-delay-ms}")
    @Transactional
    public void flushClicksToDB() {
        String pattern = statsProperties.getRedisPrefix() + "*";
        Set<String> keys = redisTemplate.keys(pattern);

        if (keys == null || keys.isEmpty()) {
            log.debug("Nenhum clique pendente para persistir.");
            return;
        }

        log.info("Persistindo cliques de {} chaves no Postgres.", keys.size());

        for (String redisKey : keys) {
            try {
                String value = redisTemplate.opsForValue().getAndDelete(redisKey);
                if (value == null) continue;

                long clicks = Long.parseLong(value);
                String shortKey = redisKey.replace(
                        statsProperties.getRedisPrefix(), "");

                repository.findByShortKey(shortKey).ifPresent(shortUrl -> {
                    shortUrl.setClickCount(shortUrl.getClickCount() + clicks);
                    repository.save(shortUrl);
                    log.debug("Persistido {} cliques para chave: {}", clicks, shortKey);
                });

            } catch (Exception e) {
                log.error("Erro ao persistir cliques para chave Redis: {}", redisKey, e);
            }
        }
    }
}
