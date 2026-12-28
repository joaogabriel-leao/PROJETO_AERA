package br.com.aera.backend.patrocinador.repository;

import br.com.aera.backend.patrocinador.domain.Patrocinador;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

/** Repositorio dos patrocinadores (empresas doadoras). */
@Repository
public interface PatrocinadorRepository
        extends JpaRepository<Patrocinador, UUID>, JpaSpecificationExecutor<Patrocinador> {

    /** Verifica se ja existe patrocinador com o CNPJ informado (somente digitos). */
    boolean existsByCnpj(String cnpj);

    /** Mesma verificacao, ignorando o proprio registro (usada na edicao). */
    boolean existsByCnpjAndIdNot(String cnpj, UUID id);
}
