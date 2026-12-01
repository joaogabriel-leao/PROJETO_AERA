package br.com.aera.backend.alunos.integration;

import br.com.aera.backend.alunos.service.StudentService;
import br.com.aera.backend.common.exception.ValidationFailedException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Cada resposta e atomica; falhas sao registradas em outra transacao apos rollback. */
@Service
public class StudentImportProcessor {
    private final ImportRecordRepository records;
    private final StudentService students;
    private final TransactionTemplate transaction;

    public StudentImportProcessor(ImportRecordRepository records, StudentService students,
            PlatformTransactionManager manager) {
        this.records = records;
        this.students = students;
        transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public String process(SheetRowMapper mapper, SheetRowMapper.Row row) {
        try {
            return transaction.execute(status -> {
                ImportRecord record = records.lockByKey(row.responseKey()).orElseGet(() -> new ImportRecord(row.responseKey()));
                if (record.completed()) return "SKIPPED";
                var request = mapper.request(row);
                String studentKey = SheetRowMapper.studentKey(request);
                var previous = records.findByStudentKey(studentKey);
                if (previous.isPresent() && previous.get().completed()) {
                    record.finish(row.payloadHash(), "DUPLICATE", null, previous.get().getStudentId());
                    records.saveAndFlush(record);
                    return "DUPLICATE";
                }
                // Reserva unica antes do create. Outra instancia nao pode cadastrar a mesma identidade.
                record.reserve(row.payloadHash(), studentKey);
                records.saveAndFlush(record);
                var created = students.create(request);
                record.finish(row.payloadHash(), "PROCESSED", studentKey, created.id());
                records.saveAndFlush(record);
                return "PROCESSED";
            });
        } catch (ConstraintViolationException | ValidationFailedException | IllegalArgumentException ex) {
            return recordFailure(row, "INVALID");
        } catch (DataIntegrityViolationException ex) {
            // Corrida de unicidade: a proxima rodada consulta o registro vencedor.
            return "RETRY";
        } catch (RuntimeException ex) {
            return recordFailure(row, "TRANSIENT_FAILURE");
        }
    }

    private String recordFailure(SheetRowMapper.Row row, String outcome) {
        try {
            return transaction.execute(status -> {
                var record = records.lockByKey(row.responseKey()).orElseGet(() -> new ImportRecord(row.responseKey()));
                if (record.completed()) return "SKIPPED";
                record.finish(row.payloadHash(), outcome, null, null);
                records.saveAndFlush(record);
                return outcome;
            });
        } catch (RuntimeException ex) {
            return "RETRY";
        }
    }
}
