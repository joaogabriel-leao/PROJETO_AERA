package br.com.aera.backend.patrocinador.service;

import br.com.aera.backend.common.exception.ResourceNotFoundException;
import br.com.aera.backend.common.exception.ValidationFailedException;
import br.com.aera.backend.common.relatorio.RelatorioPlanilha;
import br.com.aera.backend.patrimonio.dto.PageResponse;
import br.com.aera.backend.patrimonio.repository.AssetRepository;
import br.com.aera.backend.patrocinador.domain.Patrocinador;
import br.com.aera.backend.patrocinador.dto.PatrocinadorCreateRequest;
import br.com.aera.backend.patrocinador.dto.PatrocinadorResponse;
import br.com.aera.backend.patrocinador.dto.PatrocinadorSummaryResponse;
import br.com.aera.backend.patrocinador.dto.PatrocinadorUpdateRequest;
import br.com.aera.backend.patrocinador.repository.PatrocinadorRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de negocio dos patrocinadores (empresas doadoras).
 *
 * <p>CNPJ, quando informado, fica somente com os 14 digitos e nao pode se repetir.
 * Um patrocinador com itens de patrimonio vinculados nao pode ser excluido.</p>
 */
@Service
public class PatrocinadorService {

    /** Teto para o tamanho da pagina, protege contra requisicoes abusivas. */
    private static final int MAX_PAGE_SIZE = 100;
    private static final int TAMANHO_CNPJ = 14;

    private final PatrocinadorRepository repository;
    private final AssetRepository assetRepository;

    public PatrocinadorService(PatrocinadorRepository repository, AssetRepository assetRepository) {
        this.repository = repository;
        this.assetRepository = assetRepository;
    }

    /**
     * Lista patrocinadores por nome, responsavel ou CNPJ (contem, sem diferenciar maiusculas),
     * ordenados por nome.
     */
    @Transactional(readOnly = true)
    public PageResponse<PatrocinadorResponse> list(String search, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        Specification<Patrocinador> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (hasText(search)) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), like),
                        cb.like(cb.lower(root.get("contactName")), like),
                        cb.like(root.get("cnpj"), "%" + onlyDigits(search) + "%")));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "name"));
        Page<PatrocinadorResponse> result = repository.findAll(spec, pageable).map(PatrocinadorResponse::from);
        return PageResponse.from(result);
    }

    /** Total de patrocinadores cadastrados (card da Visao Geral). */
    @Transactional(readOnly = true)
    public PatrocinadorSummaryResponse summary() {
        return new PatrocinadorSummaryResponse(repository.count());
    }

    /** Busca um patrocinador pelo id ou lanca 404. */
    @Transactional(readOnly = true)
    public PatrocinadorResponse getById(UUID id) {
        return PatrocinadorResponse.from(findOrThrow(id));
    }

    /** Cadastra um patrocinador. CNPJ duplicado retorna 409. */
    @Transactional
    public PatrocinadorResponse create(PatrocinadorCreateRequest request) {
        Patrocinador patrocinador = new Patrocinador();
        patrocinador.setName(request.name().strip());
        patrocinador.setCnpj(normalizeCnpj(request.cnpj()));
        patrocinador.setContactName(normalize(request.contactName()));
        patrocinador.setPhone(normalize(request.phone()));
        patrocinador.setEmail(normalize(request.email()));
        patrocinador.setAddress(normalize(request.address()));
        patrocinador.setNotes(normalize(request.notes()));

        if (patrocinador.getCnpj() != null && repository.existsByCnpj(patrocinador.getCnpj())) {
            throw new IllegalArgumentException("Já existe um patrocinador cadastrado com este CNPJ.");
        }
        return PatrocinadorResponse.from(repository.save(patrocinador));
    }

    /** Atualizacao parcial: campos nulos nao mudam; texto opcional em branco limpa o campo. */
    @Transactional
    public PatrocinadorResponse update(UUID id, PatrocinadorUpdateRequest request) {
        Patrocinador patrocinador = findOrThrow(id);

        if (request.name() != null) {
            patrocinador.setName(request.name().strip());
        }
        if (request.cnpj() != null) {
            String cnpj = normalizeCnpj(request.cnpj());
            if (cnpj != null && repository.existsByCnpjAndIdNot(cnpj, id)) {
                throw new IllegalArgumentException("Já existe um patrocinador cadastrado com este CNPJ.");
            }
            patrocinador.setCnpj(cnpj);
        }
        if (request.contactName() != null) {
            patrocinador.setContactName(normalize(request.contactName()));
        }
        if (request.phone() != null) {
            patrocinador.setPhone(normalize(request.phone()));
        }
        if (request.email() != null) {
            patrocinador.setEmail(normalize(request.email()));
        }
        if (request.address() != null) {
            patrocinador.setAddress(normalize(request.address()));
        }
        if (request.notes() != null) {
            patrocinador.setNotes(normalize(request.notes()));
        }
        return PatrocinadorResponse.from(repository.save(patrocinador));
    }

    /** Exclui um patrocinador. Bloqueia a exclusao se houver itens de patrimonio vinculados. */
    @Transactional
    public void delete(UUID id) {
        Patrocinador patrocinador = findOrThrow(id);
        long vinculados = assetRepository.countBySponsorId(id);
        if (vinculados > 0) {
            throw new IllegalArgumentException("Não é possível excluir este patrocinador: há "
                    + vinculados + " item(ns) de patrimônio vinculado(s). Remova o vínculo desses itens antes de excluir.");
        }
        repository.delete(patrocinador);
    }

    /** Relatorio com todos os patrocinadores cadastrados, ordenados por nome. */
    @Transactional(readOnly = true)
    public RelatorioPlanilha.Tabela exportarPlanilha() {
        List<String> cabecalho = List.of(
                "Empresa", "CNPJ", "Responsável", "Telefone", "E-mail", "Endereço", "Observações");
        List<List<Object>> linhas = repository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(p -> Arrays.<Object>asList(
                        p.getName(),
                        p.getCnpj(),
                        p.getContactName(),
                        p.getPhone(),
                        p.getEmail(),
                        p.getAddress(),
                        p.getNotes()))
                .toList();
        return new RelatorioPlanilha.Tabela("Patrocinadores", cabecalho, linhas);
    }

    // ---- Auxiliares internos ----

    private Patrocinador findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Patrocinador nao encontrado para o id '" + id + "'."));
    }

    /**
     * Mantem somente os digitos. Vazio vira nulo; qualquer outro tamanho que nao 14 e
     * recusado com 400.
     */
    private String normalizeCnpj(String value) {
        String digitos = onlyDigits(value);
        if (digitos.isEmpty()) {
            return null;
        }
        if (digitos.length() != TAMANHO_CNPJ) {
            throw new ValidationFailedException("CNPJ inválido: informe os 14 dígitos do CNPJ.");
        }
        return digitos;
    }

    private static String onlyDigits(String value) {
        return value == null ? "" : value.replaceAll("\\D", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Normaliza uma string: null/branco vira null; caso contrario, trim. */
    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
