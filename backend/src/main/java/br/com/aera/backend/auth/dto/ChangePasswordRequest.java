package br.com.aera.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de PATCH /api/auth/senha (o proprio usuario troca a senha). */
public record ChangePasswordRequest(
        @NotBlank(message = "Informe a senha atual.") @Size(max = 128, message = "Senha invalida.") String currentPassword,
        @NotBlank(message = "Informe a nova senha.") @Size(max = 128, message = "Senha invalida.") String newPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[***]";
    }
}
