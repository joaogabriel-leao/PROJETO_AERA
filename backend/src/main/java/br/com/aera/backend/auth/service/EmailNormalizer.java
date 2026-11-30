package br.com.aera.backend.auth.service;

import java.util.Locale;

/**
 * Normaliza e-mails para comparacao: "  Ana@AERA.org " e "ana@aera.org" sao o
 * mesmo usuario. Evita contas duplicadas e furos no limite de tentativas.
 */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    public static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
