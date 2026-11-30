package br.com.aera.backend.auth.security;

import br.com.aera.backend.common.exception.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Escreve erros de seguranca (401/403/429) no mesmo formato JSON do
 * {@code GlobalExceptionHandler}, que o frontend ja sabe ler.
 *
 * <p>O campo {@code error} carrega um codigo estavel quando o frontend
 * precisa reagir de forma especifica (ex.: renovar o token CSRF).</p>
 */
@Component
public class SecurityErrorWriter {

    public static final String CSRF_INVALID = "CSRF_TOKEN_INVALID";
    public static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";

    private final ObjectMapper objectMapper;

    public SecurityErrorWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void write(HttpServletResponse response, int status, String error, String message) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(status, error, message));
    }
}
