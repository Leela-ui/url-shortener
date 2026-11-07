package com.ruanziin.url_shortener.controller;

import com.ruanziin.url_shortener.dto.CreateUrlRequest;
import com.ruanziin.url_shortener.dto.ShortUrlResponse;
import com.ruanziin.url_shortener.dto.ShortUrlStatsResponse;
import com.ruanziin.url_shortener.dto.UrlPageResponse;
import com.ruanziin.url_shortener.service.UrlShortenerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;

@RestController
@Tag(name = "URLs", description = "Encurtamento e gerenciamento de URLs")
public class UrlController {

    private final UrlShortenerService service;

    public UrlController(UrlShortenerService service) {
        this.service = service;
    }

    @GetMapping("/")
    public ResponseEntity<Map<String, String>> info() {
        return ResponseEntity.ok(Map.of(
                "service", "url-shortener",
                "status", "running",
                "health", "http://localhost:8080/actuator/health",
                "docs", "http://localhost:8080/docs"
        ));
    }

    @Operation(summary = "Encurtar uma URL",
            description = "Recebe uma URL longa e retorna uma versão encurtada. " +
                    "Se a URL já foi encurtada antes, retorna a chave existente.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "URL encurtada com sucesso"),
            @ApiResponse(responseCode = "400", description = "URL inválida ou em branco")
    })
    @PostMapping("/api/urls")
    public ResponseEntity<ShortUrlResponse> shorten(
            @Valid @RequestBody CreateUrlRequest request) {

        ShortUrlResponse response = service.shorten(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Redirecionar para URL original",
            description = "Redireciona para a URL original. Usa cache Redis (24h). " +
                    "Retorna 410 se o link expirou.")
    @ApiResponses({
            @ApiResponse(responseCode = "302", description = "Redirecionamento para URL original"),
            @ApiResponse(responseCode = "404", description = "Chave não encontrada"),
            @ApiResponse(responseCode = "410", description = "Link expirado")
    })
    @GetMapping("/{shortKey}")
    public ResponseEntity<Void> redirect(
            @PathVariable String shortKey) {

        String originalUrl = service.resolveKey(shortKey);
        return ResponseEntity
                .status(HttpStatus.FOUND)
                .location(URI.create(originalUrl))
                .build();
    }

    @Operation(summary = "Deletar uma URL",
            description = "Remove permanentemente uma URL encurtada e seu cache.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "URL deletada com sucesso"),
            @ApiResponse(responseCode = "404", description = "Chave não encontrada")
    })
    @DeleteMapping("/api/urls/{shortKey}")
    public ResponseEntity<Void> delete(@PathVariable String shortKey) {
        service.delete(shortKey);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Buscar estatísticas de uma URL",
            description = "Retorna dados e total de cliques de uma URL encurtada.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estatísticas retornadas"),
            @ApiResponse(responseCode = "404", description = "Chave não encontrada")
    })
    @GetMapping("/api/urls/{shortKey}/stats")
    public ResponseEntity<ShortUrlStatsResponse> stats(@PathVariable String shortKey) {
        return ResponseEntity.ok(service.getStats(shortKey));
    }

    @Operation(summary = "Listar todas as URLs",
            description = "Retorna lista paginada de todas as URLs encurtadas.")
    @ApiResponse(responseCode = "200", description = "Lista retornada com sucesso")
    @GetMapping("/api/urls")
    public ResponseEntity<UrlPageResponse> listAll(
            @PageableDefault(size = 10, sort = "createdAt",
                             direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(service.listAll(pageable));
    }

}
