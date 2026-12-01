package br.com.aera.backend.alunos.integration;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ImportRecordRepository extends JpaRepository<ImportRecord, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ImportRecord r where r.responseKey = :key")
    Optional<ImportRecord> lockByKey(@Param("key") String key);
    Optional<ImportRecord> findByStudentKey(String studentKey);
}
