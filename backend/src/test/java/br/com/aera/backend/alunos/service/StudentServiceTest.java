package br.com.aera.backend.alunos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.aera.backend.alunos.domain.StudentStatus;
import br.com.aera.backend.alunos.dto.StudentCreateRequest;
import br.com.aera.backend.alunos.dto.StudentDetailResponse;
import br.com.aera.backend.alunos.dto.StudentUpdateRequest;
import br.com.aera.backend.alunos.repository.StudentRepository;
import br.com.aera.backend.common.exception.ResourceNotFoundException;
import br.com.aera.backend.common.exception.ValidationFailedException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolationException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Integracao real entre service, validacao, transacoes, repository e H2. */
@SpringBootTest
class StudentServiceTest {

    @Autowired
    private StudentService service;

    @Autowired
    private StudentRepository repository;

    @Autowired
    private ObjectMapper mapper;

    @BeforeEach
    @AfterEach
    void limparAlunos() {
        repository.deleteAll();
    }

    @Test
    void deveCadastrarGerandoIdentificacaoCodigoEDataNoServidor() {
        StudentDetailResponse saved = service.create(createRequest(Map.of()));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.code()).matches("ALU-\\d{4}");
        assertThat(saved.createdAt()).isNotNull();
        assertThat(saved.status()).isEqualTo(StudentStatus.ATIVO);
        assertThat(saved.cpf()).isNull();
        assertThat(repository.count()).isEqualTo(1);
        assertThat(service.getById(saved.id()).fullName()).isEqualTo("Aluno ficticio");
    }

    @Test
    void deveCadastrarEConsultarTodosOsCamposOpcionais() {
        Map<String, Object> payload = cadastroCompleto();
        StudentDetailResponse saved = service.create(mapper.convertValue(payload, StudentCreateRequest.class));
        JsonNode loaded = mapper.valueToTree(service.getById(saved.id()));

        payload.forEach((field, value) -> assertThat(loaded.get(field))
                .as(field).isEqualTo(mapper.valueToTree(value)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"fullName", "birthDate", "status", "sex", "phone"})
    void deveRejeitarCadastroSemCampoObrigatorio(String field) {
        Map<String, Object> payload = cadastroMinimo();
        payload.remove(field);

        assertThatThrownBy(() -> service.create(mapper.convertValue(payload, StudentCreateRequest.class)))
                .isInstanceOf(ConstraintViolationException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void deveRejeitarNomeEmBrancoENascimentoFuturoNoCadastro() {
        assertThatThrownBy(() -> service.create(createRequest(Map.of("fullName", "   "))))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> service.create(createRequest(Map.of(
                "birthDate", LocalDate.now().plusDays(1).toString()))))
                .isInstanceOf(ConstraintViolationException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void deveExcluirAlunoExistenteERejeitarNovaExclusao() {
        StudentDetailResponse saved = service.create(createRequest(Map.of()));

        service.delete(saved.id());

        assertThat(repository.existsById(saved.id())).isFalse();
        assertThatThrownBy(() -> service.delete(saved.id()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.getById(saved.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deveRejeitarExclusaoDeAlunoInexistente() {
        assertThatThrownBy(() -> service.delete(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deveRejeitarExclusaoSemId() {
        assertThatThrownBy(() -> service.delete(null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"consulta", "atualizacao", "situacao"})
    void deveTratarAlunoNaoEncontrado(String operation) {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> {
            switch (operation) {
                case "consulta" -> service.getById(missing);
                case "atualizacao" -> service.update(missing, updateRequest(Map.of("fullName", "Outro aluno ficticio")));
                case "situacao" -> service.updateStatus(missing, StudentStatus.INATIVO);
                default -> throw new AssertionError("Operacao de teste desconhecida.");
            }
        }).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deveBuscarPorNomeCodigoOuResponsavelSemDiferenciarMaiusculas() {
        StudentDetailResponse saved = service.create(createRequest(Map.of(
                "fullName", "Aluno Azul Ficticio", "guardianName", "Responsavel Verde Ficticio")));
        service.create(createRequest(Map.of("fullName", "Outro aluno ficticio")));

        assertThat(service.list("  AZUL  ", null, null, null, 0, 20).content())
                .extracting(item -> item.id()).containsExactly(saved.id());
        assertThat(service.list("VERDE", null, null, null, 0, 20).content())
                .extracting(item -> item.id()).containsExactly(saved.id());
        assertThat(service.list(saved.code().toLowerCase(), null, null, null, 0, 20).content())
                .extracting(item -> item.id()).containsExactly(saved.id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"%", "_", "\\"})
    void deveBuscarCuringasComoTextoLiteral(String symbol) {
        StudentDetailResponse saved = service.create(createRequest(Map.of("fullName", "Aluno " + symbol + " ficticio")));
        service.create(createRequest(Map.of("fullName", "Aluno comum ficticio")));

        assertThat(service.list(symbol, null, null, null, 0, 20).content())
                .extracting(item -> item.id()).containsExactly(saved.id());
    }

    @Test
    void deveCombinarBuscaSituacaoEModalidade() {
        StudentDetailResponse saved = service.create(createRequest(Map.of("modality", "Surf")));
        service.create(createRequest(Map.of("modality", "Surf", "status", "INATIVO")));
        service.create(createRequest(Map.of("modality", "Bodyboard")));

        assertThat(service.list("aluno", StudentStatus.ATIVO, "  SURF  ", null, 0, 20).content())
                .extracting(item -> item.id()).containsExactly(saved.id());
        assertThat(service.list(null, StudentStatus.INATIVO, null, null, 0, 20).totalElements()).isEqualTo(1);
        assertThat(service.list(null, null, "Bodyboard", null, 0, 20).totalElements()).isEqualTo(1);
    }

    @Test
    void devePaginarSemRepetirRegistrosComOrdenacaoEstavel() {
        for (int i = 0; i < 3; i++) {
            service.create(createRequest(Map.of("fullName", "Aluno ficticio " + i)));
        }
        var first = service.list(null, null, null, null, 0, 2);
        var second = service.list(null, null, null, null, 1, 2);

        assertThat(first.totalElements()).isEqualTo(3);
        assertThat(first.totalPages()).isEqualTo(2);
        assertThat(first.page()).isZero();
        assertThat(first.size()).isEqualTo(2);
        assertThat(first.content()).hasSize(2);
        assertThat(second.content()).hasSize(1);
        List<String> codes = new ArrayList<>();
        first.content().forEach(item -> codes.add(item.code()));
        second.content().forEach(item -> codes.add(item.code()));
        assertThat(codes).doesNotHaveDuplicates().isSorted();
        assertThat(service.list(null, null, null, null, 10, 2).content()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"-1,0,0,1", "0,-5,0,1", "-5,10000,0,100"})
    void deveNormalizarPaginacao(int page, int size, int expectedPage, int expectedSize) {
        var result = service.list(null, null, null, null, page, size);

        assertThat(result.page()).isEqualTo(expectedPage);
        assertThat(result.size()).isEqualTo(expectedSize);
        assertThat(result.totalElements()).isZero();
        assertThat(result.totalPages()).isZero();
    }

    @Test
    void deveFiltrarPorSexoSemDiferenciarMaiusculas() {
        StudentDetailResponse masculino = service.create(createRequest(Map.of("sex", "Masculino")));
        service.create(createRequest(Map.of("sex", "Feminino")));
        service.create(createRequest(Map.of("sex", "Prefiro não informar")));

        assertThat(service.list(null, null, null, "  masculino ", 0, 20).content())
                .extracting(item -> item.id()).containsExactly(masculino.id());
        assertThat(service.list(null, null, null, "Feminino", 0, 20).totalElements()).isEqualTo(1);
        assertThat(service.list(null, null, null, null, 0, 20).totalElements()).isEqualTo(3);
    }

    @Test
    void deveIgnorarFiltrosEmBrancoERetornarVazioQuandoNaoHaCorrespondencia() {
        service.create(createRequest(Map.of()));

        assertThat(service.list("  ", null, "\t", null, 0, 20).totalElements()).isEqualTo(1);
        assertThat(service.list("inexistente", null, null, null, 0, 20).content()).isEmpty();
    }

    @Test
    void devePreservarCamposOmitidosEIdentificacaoNaAtualizacaoParcial() {
        var created = service.create(mapper.convertValue(cadastroCompleto(), StudentCreateRequest.class));
        var before = service.getById(created.id());
        var updated = service.update(created.id(), updateRequest(Map.of("fullName", "Nome ficticio atualizado")));

        assertThat(updated.fullName()).isEqualTo("Nome ficticio atualizado");
        assertThat(updated).usingRecursiveComparison().ignoringFields("fullName").isEqualTo(before);
        assertThat(service.getById(created.id())).isEqualTo(updated);
    }

    @Test
    void deveAtualizarTodosOsCamposCadastrais() {
        var created = service.create(createRequest(Map.of()));
        Map<String, Object> payload = cadastroCompleto();
        payload.put("status", "INATIVO");
        var updated = service.update(created.id(), updateRequest(payload));
        JsonNode result = mapper.valueToTree(service.getById(updated.id()));

        payload.forEach((field, value) -> assertThat(result.get(field))
                .as(field).isEqualTo(mapper.valueToTree(value)));
        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.code()).isEqualTo(created.code());
    }

    @Test
    void devePreservarValoresEmAtualizacaoVaziaOuComNullExplicito() throws Exception {
        var created = service.create(mapper.convertValue(cadastroCompleto(), StudentCreateRequest.class));
        var before = service.getById(created.id());

        assertThat(service.update(created.id(), updateRequest(Map.of()))).isEqualTo(before);
        var nullRequest = mapper.readValue("{\"phone\":null,\"startDate\":null}", StudentUpdateRequest.class);
        assertThat(service.update(created.id(), nullRequest)).isEqualTo(before);
    }

    @Test
    void deveLimparCamposOpcionaisExplicitamenteIncluindoData() {
        var created = service.create(mapper.convertValue(cadastroCompleto(), StudentCreateRequest.class));
        var updated = service.update(created.id(), updateRequest(Map.of(
                "clearFields", List.of("rg", "cpf", "startDate"))));

        assertThat(updated.rg()).isNull();
        assertThat(updated.cpf()).isNull();
        assertThat(updated.startDate()).isNull();
        assertThat(updated.phone()).isEqualTo("00000000000");
        assertThat(service.getById(created.id())).isEqualTo(updated);
    }

    @Test
    void deveNormalizarEspacosELimparTextoOpcionalVazio() {
        var created = service.create(createRequest(Map.of("fullName", "  Aluno ficticio  ",
                "phone", "00000000000", "email", "aluno@example.invalid", "notes", "Texto ficticio")));
        assertThat(created.fullName()).isEqualTo("Aluno ficticio");

        var updated = service.update(created.id(), updateRequest(Map.of(
                "whatsapp", "   ", "email", "", "notes", "", "city", "  Cidade ficticia  ")));

        assertThat(updated.whatsapp()).isNull();
        assertThat(updated.email()).isNull();
        assertThat(updated.notes()).isNull();
        assertThat(updated.city()).isEqualTo("Cidade ficticia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"id", "code", "createdAt", "fullName", "birthDate", "status", "desconhecido"})
    void deveRejeitarLimpezaDeCampoObrigatorioTecnicoOuDesconhecido(String field) {
        var created = service.create(createRequest(Map.of()));

        assertThatThrownBy(() -> service.update(created.id(), updateRequest(Map.of("clearFields", List.of(field)))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.getById(created.id()).fullName()).isEqualTo(created.fullName());
    }

    @Test
    void deveReverterTransacaoQuandoAtualizacaoELimpezaDoMesmoCampoConflitam() {
        var created = service.create(createRequest(Map.of("notes", "Texto ficticio original")));
        var before = service.getById(created.id());

        assertThatThrownBy(() -> service.update(created.id(), updateRequest(Map.of(
                "fullName", "Nome ficticio alterado", "notes", "Outro texto ficticio",
                "clearFields", List.of("notes")))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.getById(created.id())).isEqualTo(before);
    }

    @Test
    void deveExigirResponsavelParaMenorDeIdadeNoCadastro() {
        Map<String, Object> payload = cadastroMinimo();
        payload.put("birthDate", LocalDate.now().minusYears(10).toString());
        payload.remove("guardianName");
        payload.remove("guardianPhone");

        assertThatThrownBy(() -> service.create(mapper.convertValue(payload, StudentCreateRequest.class)))
                .isInstanceOf(ValidationFailedException.class)
                .hasMessageContaining("menor de idade (10 anos)")
                .hasMessageContaining("nome do responsável")
                .hasMessageContaining("telefone do responsável");
        assertThat(repository.count()).isZero();
    }

    @Test
    void deveAceitarAdultoSemResponsavel() {
        Map<String, Object> payload = cadastroMinimo();
        payload.put("birthDate", LocalDate.now().minusYears(18).toString());
        payload.remove("guardianName");
        payload.remove("guardianPhone");

        assertThat(service.create(mapper.convertValue(payload, StudentCreateRequest.class)).id()).isNotNull();
    }

    @Test
    void deveRejeitarEdicaoQueApagaCampoObrigatorio() {
        var created = service.create(createRequest(Map.of()));
        var before = service.getById(created.id());

        assertThatThrownBy(() -> service.update(created.id(), updateRequest(Map.of("phone", "  "))))
                .isInstanceOf(ValidationFailedException.class).hasMessageContaining("Telefone de contato");
        assertThatThrownBy(() -> service.update(created.id(), updateRequest(Map.of("guardianPhone", ""))))
                .isInstanceOf(ValidationFailedException.class).hasMessageContaining("telefone do responsável");
        assertThat(service.getById(created.id())).isEqualTo(before);
    }

    @Test
    void deveRejeitarNascimentoFuturoENomeEmBrancoNaAtualizacao() {
        var created = service.create(createRequest(Map.of()));
        var before = service.getById(created.id());

        assertThatThrownBy(() -> service.update(created.id(), updateRequest(Map.of(
                "birthDate", LocalDate.now().plusDays(1).toString()))))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> service.update(created.id(), updateRequest(Map.of("fullName", "  "))))
                .isInstanceOf(ConstraintViolationException.class);
        assertThat(service.getById(created.id())).isEqualTo(before);
    }

    @Test
    void deveAlterarSituacaoNosDoisSentidosSemAlterarOutrosDados() {
        var created = service.create(mapper.convertValue(cadastroCompleto(), StudentCreateRequest.class));
        var before = service.getById(created.id());
        var inactive = service.updateStatus(created.id(), StudentStatus.INATIVO);

        assertThat(inactive.status()).isEqualTo(StudentStatus.INATIVO);
        assertThat(inactive).usingRecursiveComparison().ignoringFields("status").isEqualTo(before);
        assertThat(service.updateStatus(created.id(), StudentStatus.ATIVO)).isEqualTo(before);
        assertThat(service.updateStatus(created.id(), StudentStatus.ATIVO)).isEqualTo(before);
        assertThatThrownBy(() -> service.updateStatus(created.id(), null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void deveRejeitarArgumentosObrigatoriosNulos() {
        assertThatThrownBy(() -> service.create(null)).isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> service.getById(null)).isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> service.update(UUID.randomUUID(), null)).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void deveCadastrarConcorrentementeSemDuplicarIdsOuCodigos() throws Exception {
        var executor = Executors.newFixedThreadPool(4);
        var ready = new CountDownLatch(4);
        var start = new CountDownLatch(1);
        List<Future<List<StudentDetailResponse>>> futures = new ArrayList<>();
        try {
            for (int worker = 0; worker < 4; worker++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Tempo esgotado aguardando inicio do teste.");
                    }
                    List<StudentDetailResponse> results = new ArrayList<>();
                    for (int i = 0; i < 4; i++) {
                        results.add(service.create(createRequest(Map.of())));
                    }
                    return results;
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<StudentDetailResponse> results = new ArrayList<>();
            for (var future : futures) {
                results.addAll(future.get(30, TimeUnit.SECONDS));
            }

            assertThat(results).hasSize(16);
            assertThat(results).extracting(StudentDetailResponse::id).doesNotHaveDuplicates().doesNotContainNull();
            assertThat(results).extracting(StudentDetailResponse::code).doesNotHaveDuplicates().doesNotContainNull();
            assertThat(repository.count()).isEqualTo(16);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void devePersistirEditarPreservarELimparSaudeSemAlterarRelatorio() {
        var saved = service.create(createRequest(Map.of("allergies", "Alergia ficticia",
                "foodRestrictions", "Intolerancia ficticia", "disability", "Deficiencia ficticia",
                "physicalLimitations", "Limitacao independente")));
        var entity = repository.findById(saved.id()).orElseThrow();
        assertThat(entity.getDisability()).isEqualTo("Deficiencia ficticia");
        assertThat(service.getById(saved.id()).allergies()).isEqualTo("Alergia ficticia");
        assertThat(service.getById(saved.id()).foodRestrictions()).isEqualTo("Intolerancia ficticia");
        var updated = service.update(saved.id(), updateRequest(Map.of("disability", "  Outra deficiencia  ")));
        assertThat(updated.disability()).isEqualTo("Outra deficiencia");
        assertThat(updated.physicalLimitations()).isEqualTo("Limitacao independente");
        assertThat(service.update(saved.id(), updateRequest(Map.of())).disability()).isEqualTo("Outra deficiencia");
        assertThatThrownBy(() -> service.update(saved.id(), updateRequest(Map.of(
                "disability", "Conflito", "clearFields", List.of("disability")))))
                .isInstanceOf(IllegalArgumentException.class);
        var report = service.exportarPlanilha();
        assertThat(report.cabecalho()).hasSize(27).contains("Alergias", "Limitações físicas", "Restrições alimentares")
                .doesNotContain("Deficiência", "disability");
        assertThat(report.linhas().getFirst()).doesNotContain("Outra deficiencia");
        var cleared = service.update(saved.id(), updateRequest(Map.of("clearFields",
                List.of("disability", "allergies", "foodRestrictions"))));
        assertThat(cleared.disability()).isNull();
        assertThat(cleared.allergies()).isNull();
        assertThat(cleared.foodRestrictions()).isNull();
        assertThat(cleared.physicalLimitations()).isEqualTo("Limitacao independente");
        assertThat(repository.findById(saved.id()).orElseThrow().getDisability()).isNull();
        service.update(saved.id(), updateRequest(Map.of("disability", "Valor ficticio")));
        assertThat(service.update(saved.id(), updateRequest(Map.of("disability", "   "))).disability()).isNull();
    }

    private StudentCreateRequest createRequest(Map<String, Object> extra) {
        Map<String, Object> payload = cadastroMinimo();
        payload.putAll(extra);
        return mapper.convertValue(payload, StudentCreateRequest.class);
    }

    private StudentUpdateRequest updateRequest(Map<String, Object> payload) {
        return mapper.convertValue(payload, StudentUpdateRequest.class);
    }

    private Map<String, Object> cadastroMinimo() {
        return new HashMap<>(Map.of("fullName", "Aluno ficticio", "birthDate", "2010-06-15", "status", "ATIVO",
                "sex", "Feminino", "phone", "00000000000",
                "guardianName", "Responsavel ficticio", "guardianPhone", "00000000001"));
    }

    private Map<String, Object> cadastroCompleto() {
        Map<String, Object> payload = cadastroMinimo();
        payload.put("sex", "Prefiro nao informar");
        payload.put("cpf", "11122233344");
        payload.put("rg", "123456789");
        payload.put("address", "Endereco ficticio");
        payload.put("neighborhood", "Bairro ficticio");
        payload.put("city", "Cidade ficticia");
        payload.put("zipCode", "00000000");
        payload.put("phone", "00000000000");
        payload.put("whatsapp", "00000000000");
        payload.put("email", "aluno@example.invalid");
        payload.put("guardianName", "Responsavel ficticio");
        payload.put("guardianCpf", "55566677788");
        payload.put("guardianPhone", "00000000000");
        payload.put("guardianWhatsapp", "00000000000");
        payload.put("relationship", "Outro");
        payload.put("modality", "Surf");
        payload.put("level", "Iniciante");
        payload.put("classGroup", "T-1");
        payload.put("startDate", "2026-01-10");
        payload.put("notes", "Observacao ficticia");
        payload.put("importantInformation", "Informacao ficticia");
        payload.put("allergies", "Alergia ficticia");
        payload.put("physicalLimitations", "Limitacao ficticia");
        payload.put("foodRestrictions", "Restricao ficticia");
        payload.put("disability", "Deficiencia ficticia");
        return payload;
    }
}
