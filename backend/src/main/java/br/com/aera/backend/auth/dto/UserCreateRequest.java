package br.com.aera.backend.auth.dto;

import br.com.aera.backend.auth.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo de POST /api/usuarios. A senha informada e TEMPORARIA: o usuario
 * sera obrigado a troca-la no primeiro acesso.
 */
public record UserCreateRequest(
        @NotBlank(message = "Informe o nome.") @Size(max = 120, message = "O nome deve ter no maximo 120 caracteres.") String name,
        @NotBlank(message = "Informe o e-mail.") @Email(message = "E-mail invalido.") @Size(max = 255, message = "E-mail invalido.") String email,
        @NotNull(message = "Informe o perfil.") UserRole role,
        @NotBlank(message = "Informe a senha temporaria.") @Size(max = 128, message = "Senha invalida.") String temporaryPassword
) {
    @Override
    public String toString() {
        return "UserCreateRequest[name=" + name + ", email=" + email + ", role=" + role + ", temporaryPassword=***]";
    }
}
