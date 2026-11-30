package br.com.aera.backend.auth.service;

import br.com.aera.backend.common.exception.ValidationFailedException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Regras de senha, seguindo a recomendacao do NIST SP 800-63B: priorizar o
 * TAMANHO (frases-senha sao faceis de lembrar e dificeis de adivinhar) e
 * bloquear senhas obvias, em vez de exigir "1 maiuscula + 1 simbolo".
 *
 * <p>Limite maximo de 64 caracteres / 72 bytes: o BCrypt ignora tudo apos o
 * byte 72, entao aceitar mais daria uma falsa sensacao de seguranca.</p>
 */
@Component
public class PasswordPolicy {

    static final int MAX_LENGTH = 64;
    private static final int BCRYPT_MAX_BYTES = 72;

    /** Pequena lista de senhas/termos obvios. Comparacao sem maiusculas/espacos. */
    private static final Set<String> BLOCKED = Set.of(
            "123456789012", "1234567890123", "12345678901234", "qwertyuiopas",
            "senha1234567", "senhasenha12", "password1234", "passwordpassword",
            "aeraaeraaera", "aera12345678", "admin1234567", "administrador",
            "escolinhaaera", "aeraescolinha", "000000000000", "111111111111");

    private final int minLength;

    public PasswordPolicy(@Value("${app.security.password.min-length:12}") int minLength) {
        this.minLength = minLength;
    }

    /**
     * Valida a senha; lanca {@link ValidationFailedException} (HTTP 400)
     * com a mensagem para o usuario se ela nao atender as regras.
     */
    public void validate(String password, String email, String name) {
        if (password == null || password.isBlank()) {
            throw new ValidationFailedException("Informe a senha.");
        }
        if (password.length() < minLength) {
            throw new ValidationFailedException(
                    "A senha deve ter pelo menos " + minLength + " caracteres. Dica: use uma frase.");
        }
        if (password.length() > MAX_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new ValidationFailedException("A senha deve ter no maximo " + MAX_LENGTH + " caracteres.");
        }

        String compact = password.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
        if (BLOCKED.contains(compact) || compact.chars().distinct().count() <= 3) {
            throw new ValidationFailedException("Senha muito fraca ou comum. Escolha outra.");
        }

        String emailLocalPart = EmailNormalizer.normalize(email).split("@")[0];
        if (emailLocalPart.length() >= 4 && compact.contains(emailLocalPart)) {
            throw new ValidationFailedException("A senha nao pode conter o seu e-mail.");
        }
        if (name != null) {
            for (String part : name.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (part.length() >= 4 && compact.contains(part)) {
                    throw new ValidationFailedException("A senha nao pode conter o seu nome.");
                }
            }
        }
    }
}
