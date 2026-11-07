package com.ruanziin.url_shortener.dto;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.URL;

public record CreateUrlRequest(
    @NotBlank(message = "A URL não pode ser vazia.")
    @URL(message = "O valor fornecido não é uma URL válida.")
    String originalUrl
) {}
