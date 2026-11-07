package com.ruanziin.url_shortener.exception;

public class UrlExpiredException extends RuntimeException {

    private final String shortKey;

    public UrlExpiredException(String shortKey) {
        super("O link encurtado expirou: " + shortKey);
        this.shortKey = shortKey;
    }

    public String getShortKey() {
        return shortKey;
    }
}
