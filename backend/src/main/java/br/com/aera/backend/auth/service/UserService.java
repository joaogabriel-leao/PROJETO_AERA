package br.com.aera.backend.auth.service;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import br.com.aera.backend.auth.dto.UserCreateRequest;
import br.com.aera.backend.auth.dto.UserResponse;
import br.com.aera.backend.auth.dto.UserUpdateRequest;
import br.com.aera.backend.auth.repository.AppUserRepository;
import br.com.aera.backend.common.exception.ResourceNotFoundException;
import br.com.aera.backend.common.exception.ValidationFailedException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de negocio de usuarios.
 *
 * <p>Nao existe cadastro publico: so um ADMIN cria contas. Usuarios nao sao
 * excluidos, apenas desativados, para preservar o historico de quem fez o que.</p>
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;

    public UserService(AppUserRepository repository, PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return repository.findAllByOrderByNameAsc().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AppUser getActive(UUID id) {
        return repository.findById(id).filter(AppUser::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario nao encontrado."));
    }

    @Transactional
    public UserResponse create(UserCreateRequest request, UUID actorId) {
        String email = EmailNormalizer.normalize(request.email());
        String name = request.name().trim();
        if (repository.existsByEmail(email)) {
            throw new IllegalArgumentException("Ja existe um usuario com este e-mail.");
        }
        passwordPolicy.validate(request.temporaryPassword(), email, name);

        AppUser user = new AppUser();
        user.setName(name);
        user.setEmail(email);
        user.setRole(request.role());
        user.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        user.setMustChangePassword(true);
        AppUser saved = repository.save(user);
        log.info("AUDIT usuario criado id={} perfil={} por={}", saved.getId(), saved.getRole(), actorId);
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse update(UUID id, UserUpdateRequest request, UUID actorId) {
        AppUser user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario nao encontrado."));

        boolean losesAdmin = user.getRole() == UserRole.ADMIN && user.isActive()
                && ((request.role() != null && request.role() != UserRole.ADMIN)
                    || Boolean.FALSE.equals(request.active()));
        if (losesAdmin && id.equals(actorId)) {
            throw new IllegalArgumentException(
                    "Voce nao pode remover o seu proprio acesso de administrador.");
        }
        if (losesAdmin && repository.countByRoleAndActiveTrue(UserRole.ADMIN) <= 1) {
            throw new IllegalArgumentException("O sistema precisa de pelo menos um administrador ativo.");
        }

        if (request.name() != null) {
            user.setName(request.name().trim());
        }
        boolean securityChanged = false;
        if (request.email() != null) {
            String email = EmailNormalizer.normalize(request.email());
            if (!email.equals(user.getEmail())) {
                if (repository.existsByEmail(email)) {
                    throw new IllegalArgumentException("Ja existe um usuario com este e-mail.");
                }
                user.setEmail(email);
                securityChanged = true;
            }
        }
        if (request.role() != null && request.role() != user.getRole()) {
            user.setRole(request.role());
            securityChanged = true;
        }
        if (request.active() != null && request.active() != user.isActive()) {
            user.setActive(request.active());
            securityChanged = true;
        }
        if (securityChanged) {
            // Derruba as sessoes abertas: o novo perfil/situacao vale imediatamente.
            user.invalidateSessions();
            log.info("AUDIT usuario alterado id={} perfil={} ativo={} por={}",
                    id, user.getRole(), user.isActive(), actorId);
        }
        return UserResponse.from(user);
    }

    /** ADMIN define uma senha temporaria (ex.: usuario esqueceu a senha). */
    @Transactional
    public UserResponse resetPassword(UUID id, String temporaryPassword, UUID actorId) {
        AppUser user = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario nao encontrado."));
        passwordPolicy.validate(temporaryPassword, user.getEmail(), user.getName());
        user.changePasswordHash(passwordEncoder.encode(temporaryPassword), true);
        log.info("AUDIT senha redefinida id={} por={}", id, actorId);
        return UserResponse.from(user);
    }

    /** O proprio usuario troca a senha, confirmando a senha atual. */
    @Transactional
    public AppUser changeOwnPassword(UUID id, String currentPassword, String newPassword) {
        AppUser user = getActive(id);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ValidationFailedException("Senha atual incorreta.");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ValidationFailedException("A nova senha deve ser diferente da atual.");
        }
        passwordPolicy.validate(newPassword, user.getEmail(), user.getName());
        user.changePasswordHash(passwordEncoder.encode(newPassword), false);
        log.info("AUDIT senha alterada pelo proprio usuario id={}", id);
        return user;
    }

    @Transactional
    public AppUser recordLogin(UUID id) {
        AppUser user = getActive(id);
        user.setLastLoginAt(OffsetDateTime.now());
        return user;
    }
}
