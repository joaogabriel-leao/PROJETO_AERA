package br.com.aera.backend.auth.dto;

import br.com.aera.backend.auth.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corpo de PATCH /api/usuarios/{id}. Campo ausente/null preserva o valor.
 * Trocar o e-mail muda o login: as sessoes abertas da pessoa sao encerradas.
 */
public record UserUpdateRequest(
        @Size(max = 120, message = "O nome deve ter no maximo 120 caracteres.")
        @Pattern(regexp = ".*\\S.*", message = "O nome nao pode ficar em branco.") String name,
        @Pattern(regexp = ".*\\S.*", message = "Informe o e-mail.")
        @Email(message = "E-mail invalido.") @Size(max = 255, message = "E-mail invalido.") String email,
        UserRole role,
        Boolean active
) {
}
