package com.ruanziin.url_shortener.service;

import com.ruanziin.url_shortener.dto.ShortUrlStatsResponse;

public interface StatsService {

    void recordClick(String shortKey);

    ShortUrlStatsResponse getStats(String shortKey);
}
