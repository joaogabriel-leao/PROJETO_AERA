package br.com.aera.backend.auth.controller;

import br.com.aera.backend.auth.dto.PasswordResetRequest;
import br.com.aera.backend.auth.dto.UserCreateRequest;
import br.com.aera.backend.auth.dto.UserResponse;
import br.com.aera.backend.auth.dto.UserUpdateRequest;
import br.com.aera.backend.auth.security.AppUserDetails;
import br.com.aera.backend.auth.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Gestao de usuarios em /api/usuarios. Acesso restrito a ADMIN
 * (regra em SecurityConfig).
 *
 * <p>Nao ha DELETE: usuarios sao desativados (PATCH active=false) para
 * preservar o historico.</p>
 */
@RestController
@RequestMapping("/usuarios")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody UserCreateRequest request,
                               @AuthenticationPrincipal AppUserDetails actor) {
        return service.create(request, actor.getId());
    }

    @PatchMapping("/{id}")
    public UserResponse update(@PathVariable UUID id, @Valid @RequestBody UserUpdateRequest request,
                               @AuthenticationPrincipal AppUserDetails actor) {
        return service.update(id, request, actor.getId());
    }

    @PostMapping("/{id}/redefinir-senha")
    public UserResponse resetPassword(@PathVariable UUID id, @Valid @RequestBody PasswordResetRequest request,
                                      @AuthenticationPrincipal AppUserDetails actor) {
        return service.resetPassword(id, request.temporaryPassword(), actor.getId());
    }
}
