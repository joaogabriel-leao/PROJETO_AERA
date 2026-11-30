package br.com.aera.backend.auth.repository;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    /** O e-mail deve chegar ja normalizado (ver {@code EmailNormalizer}). */
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRoleAndActiveTrue(UserRole role);

    List<AppUser> findAllByOrderByNameAsc();
}
