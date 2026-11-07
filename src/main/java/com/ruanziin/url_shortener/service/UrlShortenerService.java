package com.ruanziin.url_shortener.service;

import com.ruanziin.url_shortener.dto.CreateUrlRequest;
import com.ruanziin.url_shortener.dto.ShortUrlResponse;
import com.ruanziin.url_shortener.dto.ShortUrlStatsResponse;
import com.ruanziin.url_shortener.dto.UrlPageResponse;
import org.springframework.data.domain.Pageable;

public interface UrlShortenerService {

    ShortUrlResponse shorten(CreateUrlRequest request);
    String resolveKey(String shortKey);
    void delete(String shortKey);
    ShortUrlStatsResponse getStats(String shortKey);
    UrlPageResponse listAll(Pageable pageable);
}
