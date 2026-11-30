package br.com.aera.backend.auth.dto;

import br.com.aera.backend.auth.domain.UserRole;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corpo de PATCH /api/usuarios/{id}. Campo ausente/null preserva o valor.
 * O e-mail nao e alteravel: ele identifica a pessoa no login e nos logs.
 */
public record UserUpdateRequest(
        @Size(max = 120, message = "O nome deve ter no maximo 120 caracteres.")
        @Pattern(regexp = ".*\\S.*", message = "O nome nao pode ficar em branco.") String name,
        UserRole role,
        Boolean active
) {
}
