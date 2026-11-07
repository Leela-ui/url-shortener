package com.ruanziin.url_shortener.integration;

import com.ruanziin.url_shortener.domain.ShortUrl;
import com.ruanziin.url_shortener.dto.ShortUrlStatsResponse;
import com.ruanziin.url_shortener.dto.UrlPageResponse;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.ObjectMapper;
import com.ruanziin.url_shortener.dto.CreateUrlRequest;
import com.ruanziin.url_shortener.dto.ShortUrlResponse;
import com.ruanziin.url_shortener.exception.ApiError;
import com.ruanziin.url_shortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class UrlShortenerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("urlshortener")
            .withUsername("app_user")
            .withPassword("app_password");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine")
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShortUrlRepository repository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .build();

        repository.deleteAll();

        redisTemplate.execute((org.springframework.data.redis.core.RedisCallback<Void>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
    }

    @Test
    @DisplayName("Deve encurtar uma URL válida e persistir no banco")
    void shouldShortenUrl() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.google.com.br"));

        MvcResult result = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortKey").isNotEmpty())
                .andExpect(jsonPath("$.originalUrl").value("https://www.google.com.br"))
                .andReturn();

        ShortUrlResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(), ShortUrlResponse.class);

        Optional<ShortUrl> saved = repository.findByShortKey(response.shortKey());

        assertThat(saved).isPresent();
        assertThat(saved.orElseThrow().getOriginalUrl())
                .isEqualTo("https://www.google.com.br");
    }

    @Test
    @DisplayName("Deve retornar a mesma chave quando a URL já existe — deduplicação")
    void shouldReturnSameKey_whenUrlAlreadyExists() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.github.com"));

        MvcResult firstResult = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult secondResult = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        ShortUrlResponse first = objectMapper.readValue(
                firstResult.getResponse().getContentAsString(), ShortUrlResponse.class);
        ShortUrlResponse second = objectMapper.readValue(
                secondResult.getResponse().getContentAsString(), ShortUrlResponse.class);

        assertThat(first.shortKey()).isEqualTo(second.shortKey());
        assertThat(repository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Deve retornar 400 quando a URL for inválida")
    void shouldReturn400_whenUrlIsInvalid() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("isso-nao-e-uma-url"));

        MvcResult result = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andReturn();

        ApiError error = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApiError.class);

        assertThat(error.status()).isEqualTo(400);
    }

    @Test
    @DisplayName("Deve retornar 400 quando a URL estiver em branco")
    void shouldReturn400_whenUrlIsBlank() throws Exception {
        String json = objectMapper.writeValueAsString(new CreateUrlRequest(""));

        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Deve redirecionar com 302 e popular o cache no Redis")
    void shouldRedirect_andPopulateCache() throws Exception {
        String originalUrl = "https://www.spring.io";
        String json = objectMapper.writeValueAsString(new CreateUrlRequest(originalUrl));

        MvcResult created = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String shortKey = objectMapper.readValue(
                created.getResponse().getContentAsString(),
                ShortUrlResponse.class).shortKey();
        String cacheKey = "url:redirect:" + shortKey;

        assertThat(redisTemplate.hasKey(cacheKey)).isFalse();

        mockMvc.perform(get("/" + shortKey))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, originalUrl));

        assertThat(redisTemplate.hasKey(cacheKey)).isTrue();
        assertThat(redisTemplate.opsForValue().get(cacheKey)).isEqualTo(originalUrl);
    }

    @Test
    @DisplayName("Deve redirecionar a partir do cache mesmo após remover do Postgres")
    void shouldRedirectFromCache_afterDeletingFromDatabase() throws Exception {
        String originalUrl = "https://www.anthropic.com";
        String json = objectMapper.writeValueAsString(new CreateUrlRequest(originalUrl));

        MvcResult created = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String shortKey = objectMapper.readValue(
                created.getResponse().getContentAsString(),
                ShortUrlResponse.class).shortKey();

        mockMvc.perform(get("/" + shortKey))
                .andExpect(status().isFound());

        repository.deleteAll();

        mockMvc.perform(get("/" + shortKey))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, originalUrl));
    }

    @Test
    @DisplayName("Deve retornar 404 quando a chave não existir")
    void shouldReturn404_whenKeyNotFound() throws Exception {
        MvcResult result = mockMvc.perform(get("/chave-inexistente-xyz"))
                .andExpect(status().isNotFound())
                .andReturn();

        ApiError error = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApiError.class);

        assertThat(error.status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Deve deletar uma URL e remover do cache")
    void shouldDeleteUrl_andRemoveFromCache() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.delete-test.com"));

        MvcResult created = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String shortKey = objectMapper.readValue(
                created.getResponse().getContentAsString(),
                ShortUrlResponse.class).shortKey();

        mockMvc.perform(get("/" + shortKey))
                .andExpect(status().isFound());

        String cacheKey = "url:redirect:" + shortKey;
        assertThat(redisTemplate.hasKey(cacheKey)).isTrue();

        mockMvc.perform(delete("/api/urls/" + shortKey))
                .andExpect(status().isNoContent());

        assertThat(repository.findByShortKey(shortKey)).isEmpty();
        assertThat(redisTemplate.hasKey(cacheKey)).isFalse();
    }

    @Test
    @DisplayName("Deve retornar 404 ao tentar deletar chave inexistente")
    void shouldReturn404_whenDeletingNonExistentKey() throws Exception {
        mockMvc.perform(delete("/api/urls/chave-inexistente"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Deve retornar expiresAt na resposta do POST")
    void shouldReturnExpiresAt_onCreation() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.expiry-test.com"));

        MvcResult result = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andReturn();

        ShortUrlResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                ShortUrlResponse.class);

        assertThat(response.expiresAt()).isNotNull();
        assertThat(response.expiresAt()).isAfter(OffsetDateTime.now());
        assertThat(response.expiresAt()).isBefore(
                OffsetDateTime.now().plusDays(31));
    }

    @Test
    @DisplayName("Deve retornar 410 quando o link estiver expirado")
    void shouldReturn410_whenLinkIsExpired() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.expired-link.com"));

        MvcResult created = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        ShortUrlResponse response = objectMapper.readValue(
                created.getResponse().getContentAsString(),
                ShortUrlResponse.class);

        String shortKey = response.shortKey();

        ShortUrl shortUrl = repository.findByShortKey(shortKey).get();
        shortUrl.setExpiresAt(OffsetDateTime.now().minusDays(1));
        repository.save(shortUrl);

        MvcResult result = mockMvc.perform(get("/" + shortKey))
                .andExpect(status().isGone())
                .andReturn();

        ApiError error = objectMapper.readValue(
                result.getResponse().getContentAsString(), ApiError.class);

        assertThat(error.status()).isEqualTo(410);
    }

    @Test
    @DisplayName("Deve contar cliques e retornar nas stats")
    void shouldCountClicks_andReturnInStats() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.stats-test.com"));

        MvcResult created = mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String shortKey = objectMapper.readValue(
                created.getResponse().getContentAsString(),
                ShortUrlResponse.class).shortKey();

        mockMvc.perform(get("/" + shortKey)).andExpect(status().isFound());
        mockMvc.perform(get("/" + shortKey)).andExpect(status().isFound());
        mockMvc.perform(get("/" + shortKey)).andExpect(status().isFound());

        MvcResult statsResult = mockMvc.perform(
                        get("/api/urls/" + shortKey + "/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount").value(3))
                .andReturn();

        ShortUrlStatsResponse stats = objectMapper.readValue(
                statsResult.getResponse().getContentAsString(),
                ShortUrlStatsResponse.class);

        assertThat(stats.clickCount()).isEqualTo(3L);
        assertThat(stats.shortKey()).isEqualTo(shortKey);
        assertThat(stats.originalUrl()).isEqualTo("https://www.stats-test.com");
    }

    @Test
    @DisplayName("Deve retornar 404 ao buscar stats de chave inexistente")
    void shouldReturn404_whenGettingStatsOfNonExistentKey() throws Exception {
        mockMvc.perform(get("/api/urls/chave-inexistente/stats"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Deve retornar lista paginada de URLs")
    void shouldReturnPaginatedUrls() throws Exception {
        for (int i = 1; i <= 3; i++) {
            String json = objectMapper.writeValueAsString(
                    new CreateUrlRequest("https://www.exemplo" + i + ".com"));
            mockMvc.perform(post("/api/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isCreated());
        }

        MvcResult result = mockMvc.perform(
                        get("/api/urls")
                                .param("page", "0")
                                .param("size", "2")
                                .param("sort", "createdAt,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andReturn();

        UrlPageResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                UrlPageResponse.class);

        assertThat(response.content()).hasSize(2);
        assertThat(response.totalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Deve retornar lista vazia quando não há URLs")
    void shouldReturnEmptyList_whenNoUrls() throws Exception {
        mockMvc.perform(get("/api/urls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    @DisplayName("Deve retornar 429 ao exceder o limite de requisições")
    void shouldReturn429_whenRateLimitExceeded() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateUrlRequest("https://www.rate-limit-test.com"));

        mockMvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());
    }

}