package com.ruanziin.url_shortener.dto;

import java.util.List;

public record UrlPageResponse(
        List<UrlSummaryResponse> content,
        int currentPage,
        int pageSize,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {}
