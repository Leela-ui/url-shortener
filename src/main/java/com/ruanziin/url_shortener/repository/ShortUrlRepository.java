package com.ruanziin.url_shortener.repository;

import com.ruanziin.url_shortener.domain.ShortUrl;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {

    Optional<ShortUrl> findByOriginalUrl(String originalUrl);
    Optional<ShortUrl> findByShortKey(String shortKey);

}
