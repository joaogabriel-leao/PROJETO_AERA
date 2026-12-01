package br.com.aera.backend.instituicao.repository;

import br.com.aera.backend.instituicao.domain.Instituicao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstituicaoRepository extends JpaRepository<Instituicao, Long> {
}
