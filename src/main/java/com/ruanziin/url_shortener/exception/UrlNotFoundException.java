package com.ruanziin.url_shortener.exception;

public class UrlNotFoundException extends RuntimeException {

    private final String shortKey;

    public UrlNotFoundException (String shortKey) {
        super("Nenhuma URL encontrada para a chave: " + shortKey);
        this.shortKey = shortKey;
    }

    public String getShortKey() {
        return shortKey;
    }
}
