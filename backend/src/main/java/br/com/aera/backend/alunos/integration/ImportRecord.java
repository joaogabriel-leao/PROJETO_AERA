package br.com.aera.backend.alunos.integration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** Livro de importacoes independente do ciclo de vida do aluno: sem FK/cascade. */
@Entity
@Table(name = "student_sheet_imports")
public class ImportRecord implements Persistable<String> {
    @Transient
    private boolean newRecord = true;
    @Id
    @Column(length = 64)
    private String responseKey;
    @Column(length = 64, unique = true)
    private String studentKey;
    @Column(length = 64, nullable = false)
    private String payloadHash;
    @Column(length = 32, nullable = false)
    private String outcome;
    private UUID studentId;
    @Column(nullable = false)
    private OffsetDateTime attemptedAt;
    private int attempts;

    protected ImportRecord() { }
    public ImportRecord(String key) { this.responseKey = key; }
    @Override public String getId() { return responseKey; }
    @Override public boolean isNew() { return newRecord; }
    @PostLoad @PostPersist
    private void markPersisted() { newRecord = false; }
    public String getResponseKey() { return responseKey; }
    public String getStudentKey() { return studentKey; }
    public UUID getStudentId() { return studentId; }
    public String getOutcome() { return outcome; }
    public String getPayloadHash() { return payloadHash; }
    public int getAttempts() { return attempts; }
    public boolean completed() { return "PROCESSED".equals(outcome) || "DUPLICATE".equals(outcome); }

    void reserve(String payload, String identity) {
        this.payloadHash = payload;
        this.outcome = "PROCESSING";
        this.studentKey = identity;
        this.attemptedAt = OffsetDateTime.now();
    }

    void finish(String payload, String outcome, String identity, UUID studentId) {
        this.payloadHash = payload;
        this.outcome = outcome;
        this.studentKey = identity;
        this.studentId = studentId;
        this.attemptedAt = OffsetDateTime.now();
        this.attempts++;
    }
}
