package com.ruanziin.url_shortener.keygen;

import java.security.SecureRandom;

public class Base62Encoder {

    private static final String ALPHABET =
            "abcdefghijkmnopqrstuvwxyz" +
            "ABCDEFGHJKLMNPQRSTUVWXYZ" +
            "23456789";

    private static final SecureRandom RANDOM = new SecureRandom();

    private Base62Encoder() {
        throw new UnsupportedOperationException("Utility Class");
    }

    public static String generate(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

}
