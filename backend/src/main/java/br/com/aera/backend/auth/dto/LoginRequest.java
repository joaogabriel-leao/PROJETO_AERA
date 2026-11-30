package br.com.aera.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/auth/login. Tamanhos limitados para barrar payloads abusivos. */
public record LoginRequest(
        @NotBlank(message = "Informe o e-mail.") @Size(max = 255, message = "E-mail invalido.") String email,
        @NotBlank(message = "Informe a senha.") @Size(max = 128, message = "Senha invalida.") String password
) {
    /** Nunca exibir a senha em logs ou mensagens. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=***]";
    }
}
