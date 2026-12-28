package br.com.aera.backend.patrocinador.controller;

import br.com.aera.backend.common.relatorio.RelatorioPlanilha;
import br.com.aera.backend.patrimonio.dto.PageResponse;
import br.com.aera.backend.patrocinador.dto.PatrocinadorCreateRequest;
import br.com.aera.backend.patrocinador.dto.PatrocinadorResponse;
import br.com.aera.backend.patrocinador.dto.PatrocinadorSummaryResponse;
import br.com.aera.backend.patrocinador.dto.PatrocinadorUpdateRequest;
import br.com.aera.backend.patrocinador.service.PatrocinadorService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints REST de patrocinadores em /api/patrocinadores.
 *
 * <p>Acesso: ADMIN e SECRETARIA (regras em SecurityConfig). Erros seguem o
 * handler global: validacao 400, nao encontrado 404, conflito 409.</p>
 */
@RestController
@RequestMapping("/patrocinadores")
public class PatrocinadorController {

    private final PatrocinadorService service;

    public PatrocinadorController(PatrocinadorService service) {
        this.service = service;
    }

    /** GET /api/patrocinadores?search=texto&amp;page=0&amp;size=20: lista paginada, ordenada por nome. */
    @GetMapping
    public PageResponse<PatrocinadorResponse> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(search, page, size);
    }

    /** GET /api/patrocinadores/resumo: total de empresas colaboradoras para a Visao Geral. */
    @GetMapping("/resumo")
    public PatrocinadorSummaryResponse summary() {
        return service.summary();
    }

    /** GET /api/patrocinadores/relatorio: planilha Excel (.xlsx, download) com todos os patrocinadores. */
    @GetMapping("/relatorio")
    public ResponseEntity<byte[]> relatorio() {
        return RelatorioPlanilha.resposta("patrocinadores", service.exportarPlanilha());
    }

    /** GET /api/patrocinadores/{id}: 200 com o patrocinador; 404 se nao existir. */
    @GetMapping("/{id}")
    public PatrocinadorResponse getById(@PathVariable UUID id) {
        return service.getById(id);
    }

    /** POST /api/patrocinadores: 201 com o patrocinador criado. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PatrocinadorResponse create(@Valid @RequestBody PatrocinadorCreateRequest request) {
        return service.create(request);
    }

    /** PATCH /api/patrocinadores/{id}: atualizacao parcial; 200 com o patrocinador. */
    @PatchMapping("/{id}")
    public PatrocinadorResponse update(
            @PathVariable UUID id, @Valid @RequestBody PatrocinadorUpdateRequest request) {
        return service.update(id, request);
    }

    /** DELETE /api/patrocinadores/{id}: 204; 409 se houver itens de patrimonio vinculados. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
