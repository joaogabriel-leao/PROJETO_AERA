package br.com.aera.backend.patrimonio.service;

import br.com.aera.backend.common.exception.ResourceNotFoundException;
import br.com.aera.backend.common.exception.ValidationFailedException;
import br.com.aera.backend.common.relatorio.RelatorioPlanilha;
import br.com.aera.backend.patrimonio.domain.Asset;
import br.com.aera.backend.patrimonio.domain.AssetCondition;
import br.com.aera.backend.patrimonio.domain.AssetStatus;
import br.com.aera.backend.patrimonio.dto.AssetCreateRequest;
import br.com.aera.backend.patrimonio.dto.AssetResponse;
import br.com.aera.backend.patrimonio.dto.AssetSummaryResponse;
import br.com.aera.backend.patrimonio.dto.AssetUpdateRequest;
import br.com.aera.backend.patrimonio.dto.PageResponse;
import br.com.aera.backend.patrimonio.repository.AssetRepository;
import br.com.aera.backend.patrocinador.domain.Patrocinador;
import br.com.aera.backend.patrocinador.repository.PatrocinadorRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de negocio do modulo de patrimonio/materiais.
 *
 * <p>Fica entre o controller (HTTP) e o repositorio (banco). Aqui moram:
 * geracao de id e codigo, validacoes de negocio, montagem de filtros e
 * conversao entre entidade e DTOs.</p>
 */
@Service
public class AssetService {

    private static final String CODE_PREFIX = "PAT-";

    /** Teto para o tamanho da pagina, protege contra requisicoes abusivas. */
    private static final int MAX_PAGE_SIZE = 100;

    private final AssetRepository repository;
    private final PatrocinadorRepository sponsorRepository;

    public AssetService(AssetRepository repository, PatrocinadorRepository sponsorRepository) {
        this.repository = repository;
        this.sponsorRepository = sponsorRepository;
    }

    /**
     * Cria um novo item.
     *
     * <p>Gera um id (UUID). Se o cliente nao informar o codigo, gera um
     * sequencial (PAT-0001, PAT-0002...). Se informar, valida que nao esta
     * duplicado.</p>
     */
    @Transactional
    public AssetResponse create(AssetCreateRequest request) {
        Asset asset = new Asset();
        asset.setId(UUID.randomUUID().toString());

        String code = normalize(request.code());
        if (code == null) {
            code = generateNextCode();
        } else if (repository.existsByCode(code)) {
            throw new IllegalArgumentException("Código duplicado: já existe um item com o código '" + code + "'. Informe outro código ou deixe em branco para gerar automaticamente.");
        }
        asset.setCode(code);

        asset.setName(request.name().strip());
        asset.setDescription(request.description().strip());
        asset.setCategory(request.category());
        asset.setQuantity(request.quantity());
        asset.setUnit(request.unit());
        asset.setLocation(normalize(request.location()));
        asset.setCondition(request.condition());
        asset.setStatus(request.status());
        asset.setAcquisitionDate(request.acquisitionDate());
        asset.setAcquisitionValue(request.acquisitionValue());
        asset.setSupplier(normalize(request.supplier()));
        asset.setNotes(normalize(request.notes()));
        asset.setSponsor(resolveSponsor(request.sponsorId()));

        return AssetResponse.from(repository.save(asset));
    }

    /**
     * Lista itens com filtros opcionais e paginacao.
     *
     * @param search   texto buscado em codigo ou nome (contains, case-insensitive)
     * @param category filtro exato por categoria
     * @param status   filtro exato por situacao
     * @param condition filtro exato por estado de conservacao
     * @param location filtro por localizacao (contains, case-insensitive)
     * @param archived true lista somente os arquivados; false lista somente os ativos
     * @param page     numero da pagina (base 0)
     * @param size     tamanho da pagina
     */
    @Transactional(readOnly = true)
    public PageResponse<AssetResponse> list(
            String search,
            String category,
            AssetStatus status,
            AssetCondition condition,
            String location,
            boolean archived,
            int page,
            int size) {

        // Protege contra valores abusivos ou invalidos de paginacao:
        // - size limitado entre 1 e MAX_PAGE_SIZE (evita carregar tudo na memoria / DoS)
        // - page nunca negativa
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);

        Specification<Asset> spec = buildSpecification(search, category, status, condition, location, archived);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "code"));

        Page<AssetResponse> result = repository.findAll(spec, pageable).map(AssetResponse::from);
        return PageResponse.from(result);
    }

    /** Busca um item por id ou lanca 404. */
    @Transactional(readOnly = true)
    public AssetResponse getById(String id) {
        return AssetResponse.from(findOrThrow(id));
    }

    /**
     * Atualizacao parcial (PATCH): aplica apenas os campos nao nulos recebidos.
     */
    @Transactional
    public AssetResponse update(String id, AssetUpdateRequest request) {
        Asset asset = findOrThrow(id);

        if (request.name() != null) {
            asset.setName(request.name());
        }
        if (request.description() != null) {
            asset.setDescription(request.description().strip());
        }
        if (request.category() != null) {
            asset.setCategory(request.category());
        }
        if (request.quantity() != null) {
            asset.setQuantity(request.quantity());
        }
        if (request.unit() != null) {
            asset.setUnit(request.unit());
        }
        if (request.location() != null) {
            asset.setLocation(normalize(request.location()));
        }
        if (request.condition() != null) {
            asset.setCondition(request.condition());
        }
        if (request.status() != null) {
            asset.setStatus(request.status());
        }
        if (request.acquisitionDate() != null) {
            asset.setAcquisitionDate(request.acquisitionDate());
        }
        if (request.acquisitionValue() != null) {
            asset.setAcquisitionValue(request.acquisitionValue());
        }
        if (request.supplier() != null) {
            asset.setSupplier(normalize(request.supplier()));
        }
        if (request.notes() != null) {
            asset.setNotes(normalize(request.notes()));
        }
        if (request.archived() != null) {
            asset.setArchived(request.archived());
        }
        if (request.sponsorId() != null) {
            asset.setSponsor(resolveSponsor(request.sponsorId()));
        }

        return AssetResponse.from(repository.save(asset));
    }

    /**
     * Remove um item pelo id.
     *
     * <p>Verifica a existencia antes (via {@link #findOrThrow}) para retornar
     * 404 quando o id nao existe, em vez de falhar silenciosamente.</p>
     */
    @Transactional
    public void delete(String id) {
        Asset asset = findOrThrow(id);
        repository.delete(asset);
    }

    /**
     * Monta o resumo do patrimonio para o Dashboard: total de itens e
     * contagens por situacao/estado relevantes. Itens arquivados nao entram.
     */
    @Transactional(readOnly = true)
    public AssetSummaryResponse summary() {
        return new AssetSummaryResponse(
                repository.countByArchived(false),
                repository.countByStatusAndArchived(AssetStatus.DISPONIVEL, false),
                repository.countByStatusAndArchived(AssetStatus.EM_USO, false),
                repository.countByStatusAndArchived(AssetStatus.EM_MANUTENCAO, false),
                repository.countByConditionAndArchived(AssetCondition.DANIFICADO, false)
        );
    }

    // ---- Auxiliares internos ----

    private Asset findOrThrow(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Item de patrimonio nao encontrado para o id '" + id + "'."));
    }

    /**
     * Monta o filtro dinamico. A condicao de arquivamento e sempre aplicada;
     * os demais parametros so viram condicao se estiverem preenchidos.
     * As condicoes sao combinadas com AND.
     */
    private Specification<Asset> buildSpecification(
            String search,
            String category,
            AssetStatus status,
            AssetCondition condition,
            String location,
            boolean archived) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get("archived"), archived));

            if (hasText(search)) {
                String like = "%" + search.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), like),
                        cb.like(cb.lower(root.get("name")), like)
                ));
            }
            if (hasText(category)) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (condition != null) {
                predicates.add(cb.equal(root.get("condition"), condition));
            }
            if (hasText(location)) {
                predicates.add(cb.like(
                        cb.lower(root.get("location")),
                        "%" + location.toLowerCase(Locale.ROOT) + "%"));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Gera o proximo codigo sequencial no padrao PAT-0001.
     * Le o maior codigo existente e incrementa.
     */
    private String generateNextCode() {
        List<String> top = repository.findGeneratedCodesOrdered(PageRequest.of(0, 1));
        int next = 1;
        if (!top.isEmpty()) {
            String lastCode = top.get(0);
            try {
                next = Integer.parseInt(lastCode.substring(CODE_PREFIX.length())) + 1;
            } catch (NumberFormatException ignored) {
                // Se o ultimo codigo nao seguir o padrao numerico, recomeca do 1.
                next = 1;
            }
        }
        // Garante unicidade mesmo diante de codigos manuais que colidam.
        String candidate = formatCode(next);
        while (repository.existsByCode(candidate)) {
            next++;
            candidate = formatCode(next);
        }
        return candidate;
    }

    /**
     * Converte o id recebido no patrocinador. Vazio retorna nulo (sem patrocinador).
     * Id invalido ou inexistente retorna 400, pedindo que o usuario escolha de novo.
     */
    private Patrocinador resolveSponsor(String sponsorId) {
        if (sponsorId == null || sponsorId.isBlank()) {
            return null;
        }
        UUID id;
        try {
            id = UUID.fromString(sponsorId.trim());
        } catch (IllegalArgumentException ex) {
            throw new ValidationFailedException("Patrocinador inválido. Escolha novamente na lista.");
        }
        return sponsorRepository.findById(id)
                .orElseThrow(() -> new ValidationFailedException(
                        "Patrocinador selecionado não existe mais. Atualize a página e escolha novamente."));
    }

    private String formatCode(int number) {
        return CODE_PREFIX + String.format("%04d", number);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Normaliza uma string: null/branco vira null; caso contrario, trim. */
    private static final Map<String, String> ROTULO_CONDICAO = Map.of(
            "NOVO", "Novo",
            "BOM", "Bom",
            "REGULAR", "Regular",
            "NECESSITA_MANUTENCAO", "Necessita manutenção",
            "DANIFICADO", "Danificado",
            "INUTILIZADO", "Inutilizado");

    private static final Map<String, String> ROTULO_SITUACAO = Map.of(
            "DISPONIVEL", "Disponível",
            "EM_USO", "Em uso",
            "EMPRESTADO", "Emprestado",
            "EM_MANUTENCAO", "Em manutenção",
            "BAIXADO", "Baixado");

    /** Relatorio com todos os itens de patrimonio, ordenados por codigo. */
    @Transactional(readOnly = true)
    public RelatorioPlanilha.Tabela exportarPlanilha() {
        List<String> cabecalho = List.of(
                "Código", "Item", "Descrição", "Categoria", "Quantidade", "Unidade", "Localização",
                "Estado de conservação", "Situação", "Data de aquisição", "Valor de aquisição",
                "Fornecedor", "Patrocinador", "Observações", "Arquivado");
        List<List<Object>> linhas = repository.findAll(Sort.by(Sort.Direction.ASC, "code")).stream()
                .map(item -> Arrays.<Object>asList(
                        item.getCode(),
                        item.getName(),
                        item.getDescription(),
                        item.getCategory(),
                        item.getQuantity(),
                        item.getUnit(),
                        item.getLocation(),
                        rotulo(ROTULO_CONDICAO, item.getCondition() == null ? null : item.getCondition().name()),
                        rotulo(ROTULO_SITUACAO, item.getStatus() == null ? null : item.getStatus().name()),
                        item.getAcquisitionDate(),
                        item.getAcquisitionValue(),
                        item.getSupplier(),
                        item.getSponsor() == null ? null : item.getSponsor().getName(),
                        item.getNotes(),
                        item.isArchived() ? "Sim" : "Não"))
                .toList();
        return new RelatorioPlanilha.Tabela("Patrimônio", cabecalho, linhas);
    }

    private static String rotulo(Map<String, String> rotulos, String chave) {
        return chave == null ? null : rotulos.getOrDefault(chave, chave);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
