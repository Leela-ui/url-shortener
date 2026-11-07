package com.ruanziin.url_shortener.keygen;

public interface KeyPoolService {

    /**
     * Retorna uma chave única para ser atrelada a uma URL.
     * Tenta obter do pool Redis; cai para geração síncrona se o pool estiver vazio.
     */
    String acquireKey();
}
