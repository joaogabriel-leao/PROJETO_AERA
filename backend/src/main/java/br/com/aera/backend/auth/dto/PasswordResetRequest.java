package br.com.aera.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/usuarios/{id}/redefinir-senha (ADMIN define senha temporaria). */
public record PasswordResetRequest(
        @NotBlank(message = "Informe a senha temporaria.") @Size(max = 128, message = "Senha invalida.") String temporaryPassword
) {
    @Override
    public String toString() {
        return "PasswordResetRequest[***]";
    }
}
