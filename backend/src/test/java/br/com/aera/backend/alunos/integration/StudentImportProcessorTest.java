package br.com.aera.backend.alunos.integration;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import br.com.aera.backend.alunos.repository.StudentRepository;
import br.com.aera.backend.alunos.service.StudentService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.transaction.PlatformTransactionManager;

@SpringBootTest(properties = {"AERA_ALUNOS_SHEETS_ENABLED=false", "spring.jpa.show-sql=false"})
class StudentImportProcessorTest {
    @Autowired StudentImportProcessor processor;
    @Autowired ImportRecordRepository records;
    @Autowired StudentRepository students;
    @Autowired StudentService studentService;
    @Autowired PlatformTransactionManager transactions;
    final SheetRowMapper mapper = new SheetRowMapper(SheetRowMapperTest.HEADERS);

    @BeforeEach @AfterEach
    void clean() { records.deleteAll(); students.deleteAll(); }

    private List<String> cells(String timestamp, boolean minor) {
        return new ArrayList<>(List.of(timestamp, "Pessoa Ficticia", LocalDate.now().minusYears(minor ? 10 : 25).toString(),
                "pessoa@example.invalid", "(00) 00000-0000", "Feminino",
                minor ? "Responsavel Ficticio" : "", minor ? "+55 (00) 00000-0000" : ""));
    }

    private SheetRowMapper.Row row(String timestamp, boolean minor) { return mapper.row("origem-ficticia", cells(timestamp, minor)); }

    @Test
    void importaAdultoUsandoServicoExistente() {
        assertThat(processor.process(mapper, row("t1", false))).isEqualTo("PROCESSED");
        var student = students.findAll().getFirst();
        assertThat(student.getCode()).startsWith("ALU-");
        assertThat(student.getPhone()).isEqualTo("00000000000");
        assertThat(student.getStatus().name()).isEqualTo("ATIVO");
        assertThat(studentService.getById(student.getId()).email()).isEqualTo("pessoa@example.invalid");
        assertThat(records.findAll().getFirst().getAttempts()).isEqualTo(1);
    }

    @Test
    void importaMenorComResponsavelERejeitaSemResponsavel() {
        var invalid = cells("t1", true);
        invalid.set(6, ""); invalid.set(7, "");
        var invalidRow = mapper.row("origem-ficticia", invalid);
        assertThat(processor.process(mapper, invalidRow)).isEqualTo("INVALID");
        assertThat(students.count()).isZero();
        assertThat(records.findById(invalidRow.responseKey()).orElseThrow().getOutcome()).isEqualTo("INVALID");
        assertThat(processor.process(mapper, row("t1", true))).isEqualTo("PROCESSED");
        assertThat(students.findAll().getFirst().getGuardianName()).isEqualTo("Responsavel Ficticio");
    }

    @Test
    void preservaValidacoesDeSexoEmailTelefoneENascimento() {
        for (int field : List.of(2, 3, 4, 5)) {
            var values = cells("t" + field, false);
            values.set(field, switch (field) { case 2 -> "31/02/2000"; case 3 -> "invalido"; case 4 -> "123"; default -> ""; });
            assertThat(processor.process(mapper, mapper.row("origem-ficticia", values))).isEqualTo("INVALID");
        }
        assertThat(students.count()).isZero();
    }

    @Test
    void impedeDuplicatasPorRespostaEPorAlunoMesmoAposExclusao() {
        var original = row("t1", false);
        assertThat(processor.process(mapper, original)).isEqualTo("PROCESSED");
        assertThat(processor.process(mapper, original)).isEqualTo("SKIPPED");
        assertThat(processor.process(mapper, row("t2", false))).isEqualTo("DUPLICATE");
        studentService.delete(students.findAll().getFirst().getId());
        var changed = cells("t1", false); changed.set(1, "Outro Nome Ficticio");
        assertThat(processor.process(mapper, mapper.row("origem-ficticia", changed))).isEqualTo("SKIPPED");
        assertThat(processor.process(mapper, row("t3", false))).isEqualTo("DUPLICATE");
        assertThat(students.count()).isZero();
        assertThat(records.count()).isEqualTo(3);
    }

    @Test
    void reprocessaFalhaTransitoriaSemDeixarReservaOuAlunoParcial() {
        var failingService = mock(StudentService.class);
        when(failingService.create(any())).thenThrow(new TransientDataAccessResourceException("falha ficticia"));
        var retryProcessor = new StudentImportProcessor(records, failingService, transactions);
        var row = row("t1", false);
        assertThat(retryProcessor.process(mapper, row)).isEqualTo("TRANSIENT_FAILURE");
        assertThat(records.findById(row.responseKey()).orElseThrow().getStudentKey()).isNull();
        assertThat(students.count()).isZero();
        assertThat(processor.process(mapper, row)).isEqualTo("PROCESSED");
        assertThat(students.count()).isEqualTo(1);
    }

    @Test
    void naoDependeDaOrdemDasLinhasERejeitaCarimboAusente() {
        var missing = row("", false);
        assertThat(processor.process(mapper, missing)).isEqualTo("INVALID");
        var normal = row("t1", false);
        assertThat(processor.process(mapper, normal)).isEqualTo("PROCESSED");
        var restartedProcessor = new StudentImportProcessor(records, studentService, transactions);
        assertThat(restartedProcessor.process(mapper, normal)).isEqualTo("SKIPPED");
        assertThat(students.count()).isEqualTo(1);
    }

    @Test
    void importaRespostasCompletasVaziasEParciaisParaAdultosEMenores() {
        var healthMapper = new SheetRowMapper(SheetRowMapperTest.healthHeaders());
        int index = 0;
        for (boolean minor : List.of(false, true)) {
            for (var health : List.of(List.of("Alergia ficticia", "Restricao ficticia", "Deficiencia ficticia"),
                    List.of("", " ", ""), List.of("", "Restricao parcial", ""))) {
                var values = cells("saude" + index, minor);
                values.set(1, "Pessoa Ficticia " + index++);
                values.addAll(health);
                var response = healthMapper.row("origem-ficticia", values);
                assertThat(processor.process(healthMapper, response)).isEqualTo("PROCESSED");
                var record = records.findById(response.responseKey()).orElseThrow();
                var student = students.findById(record.getStudentId()).orElseThrow();
                assertThat(student.getAllergies()).isEqualTo(health.get(0).isBlank() ? null : health.get(0));
                assertThat(student.getFoodRestrictions()).isEqualTo(health.get(1).isBlank() ? null : health.get(1));
                assertThat(student.getDisability()).isEqualTo(health.get(2).isBlank() ? null : health.get(2));
                assertThat(student.getPhysicalLimitations()).isNull();
            }
        }
        assertThat(students.count()).isEqualTo(6);
    }

    @Test
    void validaLimitesEReprocessaSaudeCorrigidaSemCadastrarParcialmente() {
        var healthMapper = new SheetRowMapper(SheetRowMapperTest.healthHeaders());
        for (int field = 0; field < 3; field++) {
            var values = cells("limite" + field, false);
            values.set(1, "Pessoa Limite " + field);
            values.addAll(List.of("", "", ""));
            values.set(8 + field, "x".repeat(256));
            var invalid = healthMapper.row("origem-ficticia", values);
            assertThat(processor.process(healthMapper, invalid)).isEqualTo("INVALID");
            assertThat(students.count()).isEqualTo(field);
            values.set(8 + field, "x".repeat(255));
            var corrected = healthMapper.row("origem-ficticia", values);
            assertThat(corrected.responseKey()).isEqualTo(invalid.responseKey());
            assertThat(processor.process(healthMapper, corrected)).isEqualTo("PROCESSED");
            assertThat(records.findById(corrected.responseKey()).orElseThrow().getAttempts()).isEqualTo(2);
        }
        assertThat(students.count()).isEqualTo(3);
    }

    @Test
    void novasRespostasNaoAlteramConcluidosDeduplicacaoOuExclusoes() {
        var original = row("t1", false);
        assertThat(processor.process(mapper, original)).isEqualTo("PROCESSED");
        var studentId = students.findAll().getFirst().getId();
        var healthMapper = new SheetRowMapper(SheetRowMapperTest.healthHeaders());
        var values = cells("t1", false);
        values.addAll(List.of("Alergia ficticia", "Restricao ficticia", "Deficiencia ficticia"));
        var changed = healthMapper.row("origem-ficticia", values);
        assertThat(changed.responseKey()).isEqualTo(original.responseKey());
        assertThat(changed.payloadHash()).isNotEqualTo(original.payloadHash());
        assertThat(processor.process(healthMapper, changed)).isEqualTo("SKIPPED");
        assertThat(students.findById(studentId).orElseThrow().getDisability()).isNull();
        values.set(0, "t2");
        assertThat(processor.process(healthMapper, healthMapper.row("origem-ficticia", values))).isEqualTo("DUPLICATE");
        studentService.delete(studentId);
        assertThat(processor.process(healthMapper, changed)).isEqualTo("SKIPPED");
        values.set(0, "t3");
        assertThat(processor.process(healthMapper, healthMapper.row("origem-ficticia", values))).isEqualTo("DUPLICATE");
        assertThat(students.count()).isZero();
    }

    @Test
    void duasInstanciasNaoCriamMesmoAlunoConcorrentemente() throws Exception {
        var second = new StudentImportProcessor(records, studentService, transactions);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var gate = new java.util.concurrent.CountDownLatch(1);
            var first = pool.submit(() -> { gate.await(); return processor.process(mapper, row("t1", false)); });
            var other = pool.submit(() -> { gate.await(); return second.process(mapper, row("t2", false)); });
            gate.countDown();
            first.get(15, TimeUnit.SECONDS); other.get(15, TimeUnit.SECONDS);
        }
        processor.process(mapper, row("t1", false));
        processor.process(mapper, row("t2", false));
        assertThat(students.count()).isEqualTo(1);
        assertThat(records.count()).isEqualTo(2);
    }

    @Test
    void mesmaRespostaConcorrenteNaoSobrescreveReservaConcluida() throws Exception {
        var second = new StudentImportProcessor(records, studentService, transactions);
        var response = row("t1", false);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var gate = new java.util.concurrent.CountDownLatch(1);
            var futures = new ArrayList<java.util.concurrent.Future<String>>();
            for (int i = 0; i < 12; i++) {
                var worker = i % 2 == 0 ? processor : second;
                futures.add(pool.submit(() -> { gate.await(); return worker.process(mapper, response); }));
            }
            gate.countDown();
            for (var future : futures) future.get(15, TimeUnit.SECONDS);
        }
        assertThat(students.count()).isEqualTo(1);
        assertThat(records.count()).isEqualTo(1);
        assertThat(records.findAll().getFirst().getOutcome()).isEqualTo("PROCESSED");
        assertThat(records.findAll().getFirst().getStudentId()).isEqualTo(students.findAll().getFirst().getId());
    }
}
