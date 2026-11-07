package com.ruanziin.url_shortener.keygen;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service
public class KeyPoolServiceImpl implements KeyPoolService {

    private static final Logger log = LoggerFactory.getLogger(KeyPoolServiceImpl.class);

    private final StringRedisTemplate redisTemplate;
    private final KeyPoolProperties properties;

    public KeyPoolServiceImpl(StringRedisTemplate redisTemplate, KeyPoolProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    @Override
    public String acquireKey() {
        try {
            String key = redisTemplate.opsForSet().pop(properties.getRedisKey());
            if (key != null) {
                log.debug("Chave retirada do pool Redis: {}", key);
                return key;
            }
            log.warn("Pool de chaves vazio. Gerando chave de forma síncrona como fallback.");
        } catch (Exception e) {
            log.error("Erro ao acessar Redis. Gerando chave de forma síncrona como fallback.", e);
        }

        return Base62Encoder.generate(properties.getKeyLength());
    }

    @Scheduled(
            initialDelayString  = "${app.key-pool.initial-delay-ms}",
            fixedDelayString    = "${app.key-pool.refill-delay-ms}"
    )
    public void refillPool() {
        try {
            Long currentSize = redisTemplate.opsForSet().size(properties.getRedisKey());
            if (currentSize == null) currentSize = 0L;

            if (currentSize >= properties.getMinThreshold()) {
                log.debug("Pool com {} chaves. Acima do threshold {}. Nenhuma ação necessária.",
                        currentSize, properties.getMinThreshold());
                return;
            }

            log.info("Pool com {} chaves. Abaixo do threshold {}. Gerando lote de {} chaves.",
                    currentSize, properties.getMinThreshold(), properties.getBatchSize());

            Set<String> novasChaves = new HashSet<>();
            while (novasChaves.size() < properties.getBatchSize()) {
                novasChaves.add(Base62Encoder.generate(properties.getKeyLength()));
            }

            redisTemplate.opsForSet().add(
                    properties.getRedisKey(),
                    novasChaves.toArray(new String[0])
            );

            log.info("Pool reabastecido. Tamanho aproximado: {} chaves.",
                    currentSize + novasChaves.size());

        } catch (Exception e) {
            log.error("Erro ao reabastecer pool de chaves. O sistema continuará funcionando via fallback.", e);
        }
    }
}
