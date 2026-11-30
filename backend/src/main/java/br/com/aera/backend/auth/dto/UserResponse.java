package br.com.aera.backend.auth.dto;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Usuario na gestao de acessos. Nunca expoe o hash da senha. */
public record UserResponse(
        UUID id,
        String name,
        String email,
        UserRole role,
        boolean active,
        boolean mustChangePassword,
        OffsetDateTime createdAt,
        OffsetDateTime lastLoginAt
) {
    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.isActive(), user.isMustChangePassword(), user.getCreatedAt(), user.getLastLoginAt());
    }
}
