package br.com.aera.backend.auth.dto;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import java.util.UUID;

/** Dados do usuario logado (GET /api/auth/me e resposta do login). */
public record CurrentUserResponse(UUID id, String name, String email, UserRole role, boolean mustChangePassword) {

    public static CurrentUserResponse from(AppUser user) {
        return new CurrentUserResponse(user.getId(), user.getName(), user.getEmail(),
                user.getRole(), user.isMustChangePassword());
    }
}
