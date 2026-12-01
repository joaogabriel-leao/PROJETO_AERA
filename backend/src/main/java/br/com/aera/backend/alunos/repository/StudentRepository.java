package br.com.aera.backend.alunos.repository;

import br.com.aera.backend.alunos.domain.Student;
import br.com.aera.backend.alunos.domain.StudentStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

/**
 * Persistencia de alunos com operacoes basicas e suporte a filtros dinamicos,
 * seguindo o padrao do repositorio de patrimonio.
 */
@Repository
public interface StudentRepository
        extends JpaRepository<Student, UUID>, JpaSpecificationExecutor<Student> {

    long countByStatus(StudentStatus status);

    long countByCreatedAtGreaterThanEqual(OffsetDateTime since);

    boolean existsByCode(String code);

    /**
     * Codigos gerados automaticamente (ALU-0001...), do maior para o menor.
     * Ordenamos por LENGTH primeiro para que "ALU-10000" venha antes de "ALU-9999".
     */
    @Query("SELECT s.code FROM Student s WHERE s.code LIKE 'ALU-%' "
            + "ORDER BY LENGTH(s.code) DESC, s.code DESC")
    List<String> findGeneratedCodesOrdered(Pageable pageable);
}
