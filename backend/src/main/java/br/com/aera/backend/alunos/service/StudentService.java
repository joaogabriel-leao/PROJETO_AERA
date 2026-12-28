package br.com.aera.backend.alunos.service;

import br.com.aera.backend.alunos.domain.Student;
import br.com.aera.backend.alunos.domain.StudentStatus;
import br.com.aera.backend.alunos.dto.StudentCreateRequest;
import br.com.aera.backend.alunos.dto.StudentDetailResponse;
import br.com.aera.backend.alunos.dto.StudentListResponse;
import br.com.aera.backend.alunos.dto.StudentPageResponse;
import br.com.aera.backend.alunos.dto.StudentSummaryResponse;
import br.com.aera.backend.alunos.dto.StudentUpdateRequest;
import br.com.aera.backend.alunos.repository.StudentRepository;
import br.com.aera.backend.common.exception.ResourceNotFoundException;
import br.com.aera.backend.common.exception.ValidationFailedException;
import br.com.aera.backend.common.relatorio.RelatorioPlanilha;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.validation.annotation.Validated;

/**
 * Regras cadastrais de alunos. Os campos do Google Forms permanecem provisorios.
 *
 * <p>Codigos ALU-0001, ALU-0002... sao gerados em sequencia a partir do maior
 * codigo existente. A restricao unica de code no banco impede duplicacao; uma
 * colisao concorrente e rejeitada atomicamente, sem sobrescrever cadastros.</p>
 */
@Service
@Validated
public class StudentService {

    private static final String CODE_PREFIX = "ALU-";
    private static final int MAX_TENTATIVAS_CODIGO = 10;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long NEW_STUDENT_DAYS = 30;
    private static final int ADULT_AGE = 18;

    private static final Set<String> OPTIONAL_FIELDS = Set.of(
            "sex",
            "cpf",
            "rg",
            "address",
            "neighborhood",
            "city",
            "zipCode",
            "phone",
            "whatsapp",
            "email",
            "guardianName",
            "guardianCpf",
            "guardianPhone",
            "guardianWhatsapp",
            "relationship",
            "modality",
            "level",
            "classGroup",
            "startDate",
            "notes",
            "importantInformation",
            "allergies",
            "physicalLimitations",
            "foodRestrictions",
            "disability");

    private final StudentRepository repository;
    private final TransactionTemplate transactionTemplate;
    /** Serializa a geracao do codigo e o commit dentro desta instancia da aplicacao. */
    private final ReentrantLock codigoLock = new ReentrantLock();

    public StudentService(StudentRepository repository, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * Cadastra o aluno com o proximo codigo ALU-NNNN. O lock faz cada criacao gerar
     * o codigo e fazer commit antes da proxima, para que nenhuma leia um codigo
     * ainda nao gravado. A restricao unica do banco e a retentativa cobrem o caso de
     * outra instancia da aplicacao gravar ao mesmo tempo.
     */
    public StudentDetailResponse create(@NotNull @Valid StudentCreateRequest request) {
        validateGuardianForMinor(request.birthDate(), request.guardianName(), request.guardianPhone());
        codigoLock.lock();
        try {
            for (int tentativa = 1; ; tentativa++) {
                try {
                    return transactionTemplate.execute(status -> salvarNovoAluno(request));
                } catch (DataIntegrityViolationException ex) {
                    if (tentativa >= MAX_TENTATIVAS_CODIGO) {
                        throw ex;
                    }
                }
            }
        } finally {
            codigoLock.unlock();
        }
    }

    private StudentDetailResponse salvarNovoAluno(StudentCreateRequest request) {
        Student student = new Student();
        student.setCode(generateNextCode());
        student.setFullName(normalize(request.fullName()));
        student.setBirthDate(request.birthDate());
        student.setSex(normalize(request.sex()));
        student.setCpf(normalize(request.cpf()));
        student.setRg(normalize(request.rg()));
        student.setAddress(normalize(request.address()));
        student.setNeighborhood(normalize(request.neighborhood()));
        student.setCity(normalize(request.city()));
        student.setZipCode(normalize(request.zipCode()));
        student.setPhone(normalize(request.phone()));
        student.setWhatsapp(normalize(request.whatsapp()));
        student.setEmail(normalize(request.email()));
        student.setGuardianName(normalize(request.guardianName()));
        student.setGuardianCpf(normalize(request.guardianCpf()));
        student.setGuardianPhone(normalize(request.guardianPhone()));
        student.setGuardianWhatsapp(normalize(request.guardianWhatsapp()));
        student.setRelationship(normalize(request.relationship()));
        student.setModality(normalize(request.modality()));
        student.setLevel(normalize(request.level()));
        student.setClassGroup(normalize(request.classGroup()));
        student.setStartDate(request.startDate());
        student.setStatus(request.status());
        student.setNotes(normalize(request.notes()));
        student.setImportantInformation(normalize(request.importantInformation()));
        student.setAllergies(normalize(request.allergies()));
        student.setPhysicalLimitations(normalize(request.physicalLimitations()));
        student.setFoodRestrictions(normalize(request.foodRestrictions()));
        student.setDisability(normalize(request.disability()));
        return StudentDetailResponse.from(repository.saveAndFlush(student));
    }

    @Transactional(readOnly = true)
    public StudentDetailResponse getById(@NotNull UUID id) {
        return StudentDetailResponse.from(findOrThrow(id));
    }

    /**
     * Busca por nome, codigo ou responsavel sem diferenciar maiusculas.
     * Busca e filtros sao combinados com AND. Paginas iniciam em zero;
     * valores negativos sao normalizados e o tamanho fica entre 1 e 100.
     */
    @Transactional(readOnly = true)
    public StudentPageResponse list(
            String search, StudentStatus status, String modality, String sex, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "code"));
        var result = repository.findAll(buildSpecification(search, status, modality, sex), pageable)
                .map(StudentListResponse::from);
        return StudentPageResponse.from(result);
    }

    /**
     * Atualizacao parcial: null/omissao preserva o valor atual.
     * Texto opcional vazio limpa o campo, persistindo null. Textos continuam
     * sujeitos as validacoes do DTO antes da normalizacao de espacos.
     * clearFields permite limpar explicitamente qualquer campo opcional,
     * inclusive startDate. Informar e limpar o mesmo campo e rejeitado.
     * Identificador, codigo e data de cadastro nao fazem parte deste contrato.
     */
    @Transactional
    public StudentDetailResponse update(
            @NotNull UUID id, @NotNull @Valid StudentUpdateRequest request) {
        Set<String> clearFields = request.clearFields() == null ? Set.of() : request.clearFields();
        if (!OPTIONAL_FIELDS.containsAll(clearFields)) {
            throw new IllegalArgumentException("Somente campos cadastrais opcionais podem ser limpos.");
        }

        Student student = findOrThrow(id);
        if (request.fullName() != null) {
            student.setFullName(request.fullName().strip());
        }
        if (request.birthDate() != null) {
            student.setBirthDate(request.birthDate());
        }
        applyOptional("sex", request.sex(), clearFields,
                value -> student.setSex(normalize(value)));
        applyOptional("cpf", request.cpf(), clearFields,
                value -> student.setCpf(normalize(value)));
        applyOptional("rg", request.rg(), clearFields,
                value -> student.setRg(normalize(value)));
        applyOptional("address", request.address(), clearFields,
                value -> student.setAddress(normalize(value)));
        applyOptional("neighborhood", request.neighborhood(), clearFields,
                value -> student.setNeighborhood(normalize(value)));
        applyOptional("city", request.city(), clearFields,
                value -> student.setCity(normalize(value)));
        applyOptional("zipCode", request.zipCode(), clearFields,
                value -> student.setZipCode(normalize(value)));
        applyOptional("phone", request.phone(), clearFields,
                value -> student.setPhone(normalize(value)));
        applyOptional("whatsapp", request.whatsapp(), clearFields,
                value -> student.setWhatsapp(normalize(value)));
        applyOptional("email", request.email(), clearFields,
                value -> student.setEmail(normalize(value)));
        applyOptional("guardianName", request.guardianName(), clearFields,
                value -> student.setGuardianName(normalize(value)));
        applyOptional("guardianCpf", request.guardianCpf(), clearFields,
                value -> student.setGuardianCpf(normalize(value)));
        applyOptional("guardianPhone", request.guardianPhone(), clearFields,
                value -> student.setGuardianPhone(normalize(value)));
        applyOptional("guardianWhatsapp", request.guardianWhatsapp(), clearFields,
                value -> student.setGuardianWhatsapp(normalize(value)));
        applyOptional("relationship", request.relationship(), clearFields,
                value -> student.setRelationship(normalize(value)));
        applyOptional("modality", request.modality(), clearFields,
                value -> student.setModality(normalize(value)));
        applyOptional("level", request.level(), clearFields,
                value -> student.setLevel(normalize(value)));
        applyOptional("classGroup", request.classGroup(), clearFields,
                value -> student.setClassGroup(normalize(value)));
        applyOptional("startDate", request.startDate(), clearFields,
                student::setStartDate);
        if (request.status() != null) {
            student.setStatus(request.status());
        }
        applyOptional("notes", request.notes(), clearFields,
                value -> student.setNotes(normalize(value)));
        applyOptional("importantInformation", request.importantInformation(), clearFields,
                value -> student.setImportantInformation(normalize(value)));
        applyOptional("allergies", request.allergies(), clearFields,
                value -> student.setAllergies(normalize(value)));
        applyOptional("physicalLimitations", request.physicalLimitations(), clearFields,
                value -> student.setPhysicalLimitations(normalize(value)));
        applyOptional("foodRestrictions", request.foodRestrictions(), clearFields,
                value -> student.setFoodRestrictions(normalize(value)));
        applyOptional("disability", request.disability(), clearFields,
                value -> student.setDisability(normalize(value)));
        validateRequiredAfterUpdate(student);
        return StudentDetailResponse.from(repository.saveAndFlush(student));
    }

    /** Alterar para a situacao atual e permitido; nao ha outras transicoes presumidas. */
    @Transactional
    public StudentDetailResponse updateStatus(@NotNull UUID id, @NotNull StudentStatus status) {
        Student student = findOrThrow(id);
        student.setStatus(status);
        return StudentDetailResponse.from(repository.saveAndFlush(student));
    }

    /** Totais para a Visao Geral. "Novos" = cadastrados nos ultimos 30 dias. */
    @Transactional(readOnly = true)
    public StudentSummaryResponse summary() {
        return new StudentSummaryResponse(
                repository.count(),
                repository.countByStatus(StudentStatus.ATIVO),
                repository.countByStatus(StudentStatus.INATIVO),
                repository.countByCreatedAtGreaterThanEqual(OffsetDateTime.now().minusDays(NEW_STUDENT_DAYS)));
    }

    /** Exclusao definitiva do cadastro. Lanca 404 (ResourceNotFoundException) se nao existir. */
    @Transactional
    public void delete(@NotNull UUID id) {
        repository.delete(findOrThrow(id));
        repository.flush();
    }

    /**
     * Valida o estado final do aluno apos a edicao. Cobre o caso de a edicao
     * apagar um campo obrigatorio (texto vazio) ou de o aluno ser menor de idade.
     * Lancar aqui antes do save desfaz a transacao, sem gravar nada.
     */
    private void validateRequiredAfterUpdate(Student student) {
        List<String> errors = new ArrayList<>();
        if (student.getSex() == null) {
            errors.add("Sexo: campo obrigatório. Selecione uma das opções.");
        }
        if (student.getPhone() == null) {
            errors.add("Telefone de contato: campo obrigatório. Informe um telefone para contato com o aluno.");
        }
        errors.addAll(guardianErrors(
                student.getBirthDate(), student.getGuardianName(), student.getGuardianPhone()));
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(String.join("\n", errors));
        }
    }

    private void validateGuardianForMinor(LocalDate birthDate, String guardianName, String guardianPhone) {
        List<String> errors = guardianErrors(birthDate, guardianName, guardianPhone);
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(String.join("\n", errors));
        }
    }

    /** Menor de 18 anos exige nome e telefone do responsavel. */
    private List<String> guardianErrors(LocalDate birthDate, String guardianName, String guardianPhone) {
        List<String> errors = new ArrayList<>();
        if (birthDate == null) {
            return errors;
        }
        int age = Period.between(birthDate, LocalDate.now()).getYears();
        if (age >= ADULT_AGE) {
            return errors;
        }
        String prefix = "O aluno é menor de idade (" + age + " anos), por isso ";
        if (normalize(guardianName) == null) {
            errors.add(prefix + "o nome do responsável é obrigatório. Preencha \"Nome do responsável\".");
        }
        if (normalize(guardianPhone) == null) {
            errors.add(prefix + "o telefone do responsável é obrigatório. Preencha o \"Telefone\" na seção Responsável.");
        }
        return errors;
    }

    private Student findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aluno nao encontrado para o id '" + id + "'."));
    }

    /** Relatorio com todos os alunos cadastrados, ordenados por codigo. */
    @Transactional(readOnly = true)
    public RelatorioPlanilha.Tabela exportarPlanilha() {
        List<String> cabecalho = List.of(
                "Código", "Nome completo", "Data de nascimento", "Sexo", "CPF", "RG", "Endereço", "Bairro",
                "Cidade", "CEP", "Telefone", "WhatsApp", "E-mail", "Responsável", "CPF do responsável",
                "Telefone do responsável", "WhatsApp do responsável", "Parentesco", "Modalidade", "Nível",
                "Turma", "Data de entrada", "Situação", "Data de cadastro", "Alergias", "Limitações físicas", "Restrições alimentares");
        List<List<Object>> linhas = repository.findAll(Sort.by(Sort.Direction.ASC, "code")).stream()
                .map(aluno -> Arrays.<Object>asList(
                        aluno.getCode(),
                        aluno.getFullName(),
                        aluno.getBirthDate(),
                        aluno.getSex(),
                        aluno.getCpf(),
                        aluno.getRg(),
                        aluno.getAddress(),
                        aluno.getNeighborhood(),
                        aluno.getCity(),
                        aluno.getZipCode(),
                        aluno.getPhone(),
                        aluno.getWhatsapp(),
                        aluno.getEmail(),
                        aluno.getGuardianName(),
                        aluno.getGuardianCpf(),
                        aluno.getGuardianPhone(),
                        aluno.getGuardianWhatsapp(),
                        aluno.getRelationship(),
                        aluno.getModality(),
                        aluno.getLevel(),
                        aluno.getClassGroup(),
                        aluno.getStartDate(),
                        aluno.getStatus() == StudentStatus.ATIVO ? "Ativo" : "Inativo",
                        aluno.getCreatedAt() == null ? null : aluno.getCreatedAt().toLocalDate(),
                        aluno.getAllergies(),
                        aluno.getPhysicalLimitations(),
                        aluno.getFoodRestrictions()))
                .toList();
        return new RelatorioPlanilha.Tabela("Alunos", cabecalho, linhas);
    }

    /** Proximo codigo da sequencia ALU-0001 (pula codigos ja usados). */
    private String generateNextCode() {
        List<String> top = repository.findGeneratedCodesOrdered(PageRequest.of(0, 1));
        int next = 1;
        if (!top.isEmpty()) {
            try {
                next = Integer.parseInt(top.get(0).substring(CODE_PREFIX.length())) + 1;
            } catch (NumberFormatException ignored) {
                // Codigo fora do padrao numerico: recomeca do 1 e pula os existentes.
                next = 1;
            }
        }
        String candidate = formatCode(next);
        while (repository.existsByCode(candidate)) {
            next++;
            candidate = formatCode(next);
        }
        return candidate;
    }

    private String formatCode(int number) {
        return CODE_PREFIX + String.format("%04d", number);
    }

    private Specification<Student> buildSpecification(
            String search, StudentStatus status, String modality, String sex) {
        String normalizedSearch = normalize(search);
        String normalizedModality = normalize(modality);
        String normalizedSex = normalize(sex);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (normalizedSearch != null) {
                String like = "%" + escapeLike(normalizedSearch.toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), like, '\\'),
                        cb.like(cb.lower(root.get("code")), like, '\\'),
                        cb.like(cb.lower(root.get("guardianName")), like, '\\')));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (normalizedModality != null) {
                predicates.add(cb.equal(cb.lower(root.get("modality")),
                        normalizedModality.toLowerCase(Locale.ROOT)));
            }
            if (normalizedSex != null) {
                predicates.add(cb.equal(cb.lower(root.get("sex")),
                        normalizedSex.toLowerCase(Locale.ROOT)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private <T> void applyOptional(
            String field, T value, Set<String> clearFields, Consumer<T> setter) {
        if (clearFields.contains(field)) {
            if (value != null) {
                throw new IllegalArgumentException(
                        "O campo '" + field + "' nao pode ser alterado e limpo na mesma requisicao.");
            }
            setter.accept(null);
        } else if (value != null) {
            setter.accept(value);
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
