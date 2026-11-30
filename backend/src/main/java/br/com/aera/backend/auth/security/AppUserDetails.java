package br.com.aera.backend.auth.security;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Usuario autenticado, guardado na sessao HTTP.
 *
 * <p>Guarda apenas o minimo (id, e-mail, perfil e versao da sessao). O hash
 * da senha e apagado apos o login ({@link #eraseCredentials()}), para nao
 * ficar na memoria da sessao.</p>
 */
public final class AppUserDetails implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final String email;
    private final UserRole role;
    private final int sessionVersion;
    private String passwordHash;

    private AppUserDetails(UUID id, String email, UserRole role, int sessionVersion, String passwordHash) {
        this.id = id;
        this.email = email;
        this.role = role;
        this.sessionVersion = sessionVersion;
        this.passwordHash = passwordHash;
    }

    /** Usado pelo login: inclui o hash para o Spring comparar a senha. */
    public static AppUserDetails forAuthentication(AppUser user) {
        return new AppUserDetails(user.getId(), user.getEmail(), user.getRole(),
                user.getSessionVersion(), user.getPasswordHash());
    }

    /** Usado para renovar a sessao (ex.: apos trocar a senha), sem hash. */
    public static AppUserDetails forSession(AppUser user) {
        return new AppUserDetails(user.getId(), user.getEmail(), user.getRole(),
                user.getSessionVersion(), null);
    }

    public UUID getId() {
        return id;
    }

    public UserRole getRole() {
        return role;
    }

    public int getSessionVersion() {
        return sessionVersion;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.authority()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }
}
