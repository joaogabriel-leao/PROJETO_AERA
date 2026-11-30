package br.com.aera.backend.common.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configuracao de CORS (Cross-Origin Resource Sharing).
 *
 * <p>Aplicada pelo Spring Security ({@code SecurityConfig}), antes da
 * autenticacao, para que o preflight (OPTIONS) do navegador funcione.</p>
 *
 * <p>Como o login usa cookie de sessao, {@code allowCredentials(true)} e
 * necessario quando o frontend roda em outra origem. Isso so e seguro com
 * origens EXPLICITAS: nunca use "*" em {@code app.cors.allowed-origins}.
 * Em dev, o proxy do Vite deixa frontend e API na mesma origem e o CORS
 * nem entra em acao; ele fica para quem aponta o frontend direto para :8080.</p>
 */
@Configuration
public class CorsConfig {

    private final List<String> allowedOrigins;

    public CorsConfig(@Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {
        this.allowedOrigins = Arrays.stream(allowedOrigins.split("\\s*,\\s*"))
                .filter(origin -> !origin.isBlank())
                .toList();
        if (this.allowedOrigins.contains("*")) {
            throw new IllegalStateException("app.cors.allowed-origins nao pode conter '*' com cookies de sessao.");
        }
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "Accept", "X-XSRF-TOKEN"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
