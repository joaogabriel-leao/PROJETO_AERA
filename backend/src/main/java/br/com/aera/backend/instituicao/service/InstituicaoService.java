package br.com.aera.backend.instituicao.service;

import br.com.aera.backend.common.exception.ValidationFailedException;
import br.com.aera.backend.instituicao.domain.Instituicao;
import br.com.aera.backend.instituicao.dto.InstituicaoRequest;
import br.com.aera.backend.instituicao.dto.InstituicaoResponse;
import br.com.aera.backend.instituicao.repository.InstituicaoRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras dos dados cadastrais da instituicao (registro unico). */
@Service
public class InstituicaoService {

    private static final Logger log = LoggerFactory.getLogger(InstituicaoService.class);

    private final InstituicaoRepository repository;

    public InstituicaoService(InstituicaoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public InstituicaoResponse obter() {
        return repository.findById(Instituicao.REGISTRO_UNICO)
                .map(InstituicaoResponse::from)
                .orElseGet(InstituicaoResponse::vazio);
    }

    @Transactional
    public InstituicaoResponse salvar(InstituicaoRequest request, UUID actorId) {
        Instituicao registro = repository.findById(Instituicao.REGISTRO_UNICO)
                .orElseGet(() -> new Instituicao(Instituicao.REGISTRO_UNICO));
        registro.atualizar(
                request.name().trim(),
                normalizarCnpj(request.cnpj()),
                emptyToNull(request.phone()),
                emptyToNull(request.email()),
                emptyToNull(request.address()));
        Instituicao salvo = repository.save(registro);
        log.info("AUDIT instituicao alterada por={}", actorId);
        return InstituicaoResponse.from(salvo);
    }

    private static String normalizarCnpj(String cnpj) {
        if (cnpj == null || cnpj.isBlank()) {
            return null;
        }
        String digitos = cnpj.replaceAll("\\D", "");
        if (digitos.length() != 14) {
            throw new ValidationFailedException("O CNPJ deve ter 14 digitos.");
        }
        return digitos;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
