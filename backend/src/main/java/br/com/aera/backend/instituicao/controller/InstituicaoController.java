package br.com.aera.backend.instituicao.controller;

import br.com.aera.backend.auth.security.AppUserDetails;
import br.com.aera.backend.instituicao.dto.InstituicaoRequest;
import br.com.aera.backend.instituicao.dto.InstituicaoResponse;
import br.com.aera.backend.instituicao.service.InstituicaoService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dados cadastrais da instituicao em /api/instituicao. Acesso restrito a ADMIN
 * (regra em SecurityConfig).
 */
@RestController
@RequestMapping("/instituicao")
public class InstituicaoController {

    private final InstituicaoService service;

    public InstituicaoController(InstituicaoService service) {
        this.service = service;
    }

    @GetMapping
    public InstituicaoResponse obter() {
        return service.obter();
    }

    @PutMapping
    public InstituicaoResponse salvar(@Valid @RequestBody InstituicaoRequest request,
                                      @AuthenticationPrincipal AppUserDetails actor) {
        return service.salvar(request, actor.getId());
    }
}
