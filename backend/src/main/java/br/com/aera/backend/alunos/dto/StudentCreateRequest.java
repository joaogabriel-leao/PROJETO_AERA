package br.com.aera.backend.alunos.dto;

import br.com.aera.backend.alunos.domain.StudentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Dados de cadastro. Nome, nascimento, sexo, telefone de contato e situacao sao obrigatorios.
 *
 * <p>Para alunos menores de 18 anos, nome e telefone do responsavel tambem
 * sao obrigatorios (regra validada no StudentService, pois depende da idade).
 * Demais documentos e dados do responsavel sao opcionais. Os limites de tamanho
 * acompanham as colunas da entidade; os campos do Forms sao provisorios.</p>
 */
public record StudentCreateRequest(
        @NotBlank(message = "Nome completo: campo obrigatório. Informe o nome do aluno.")
        @Size(max = 65, message = "Nome completo: máximo de 65 caracteres. Reduza o texto.")
        String fullName,

        @NotNull(message = "Data de nascimento: campo obrigatório. Informe a data de nascimento do aluno.")
        @PastOrPresent(message = "Data de nascimento inválida: a data não pode estar no futuro.")
        LocalDate birthDate,

        @NotBlank(message = "Sexo: campo obrigatório. Selecione uma das opções.")
        @Size(max = 50, message = "O campo sex deve ter no maximo 50 caracteres.")
        String sex,

        @Pattern(regexp = "\\s*|\\d{11}", message = "CPF inválido: use apenas números, com 11 dígitos (sem pontos nem traço). Exemplo: 12345678901.")
        String cpf,

        @Pattern(regexp = "\\s*|\\d{6,10}[0-9X]", message = "RG inválido: use apenas números, de 7 a 11 caracteres, sem pontos nem traço (o último pode ser X). Exemplo: 123456789.")
        String rg,

        @Size(max = 60, message = "Endereço: máximo de 60 caracteres. Reduza o texto.")
        String address,

        @Size(max = 20, message = "Bairro: máximo de 20 caracteres. Reduza o texto.")
        String neighborhood,

        @Size(max = 20, message = "Cidade: máximo de 20 caracteres. Reduza o texto.")
        String city,

        @Pattern(regexp = "\\s*|\\d{8}", message = "CEP inválido: use apenas números, com 8 dígitos (sem traço). Exemplo: 88010000.")
        String zipCode,

        @NotBlank(message = "Telefone de contato: campo obrigatório. Informe um telefone para contato com o aluno.")
        @Pattern(regexp = "\\s*|\\d{11}", message = "Telefone inválido: use apenas números, com 11 dígitos (DDD + número). Exemplo: 11912345678.")
        String phone,

        @Pattern(regexp = "\\s*|\\d{11}", message = "WhatsApp inválido: use apenas números, com 11 dígitos (DDD + número). Exemplo: 11912345678.")
        String whatsapp,

        @Email(message = "O e-mail deve ter um formato valido.")
        @Size(max = 255, message = "O campo email deve ter no maximo 255 caracteres.")
        String email,

        @Size(max = 60, message = "Nome do responsável: máximo de 60 caracteres. Reduza o texto.")
        String guardianName,

        @Pattern(regexp = "\\s*|\\d{11}", message = "CPF do responsável inválido: use apenas números, com 11 dígitos (sem pontos nem traço). Exemplo: 12345678901.")
        String guardianCpf,

        @Pattern(regexp = "\\s*|\\d{11}", message = "Telefone do responsável inválido: use apenas números, com 11 dígitos (DDD + número). Exemplo: 11912345678.")
        String guardianPhone,

        @Pattern(regexp = "\\s*|\\d{11}", message = "WhatsApp do responsável inválido: use apenas números, com 11 dígitos (DDD + número). Exemplo: 11912345678.")
        String guardianWhatsapp,

        @Size(max = 100, message = "O campo relationship deve ter no maximo 100 caracteres.")
        String relationship,

        @Size(max = 100, message = "O campo modality deve ter no maximo 100 caracteres.")
        String modality,

        @Size(max = 50, message = "O campo level deve ter no maximo 50 caracteres.")
        String level,

        @Size(max = 25, message = "Turma: máximo de 25 caracteres. Reduza o texto.")
        String classGroup,

        LocalDate startDate,

        @NotNull(message = "Situação: campo obrigatório. Escolha Ativo ou Inativo.")
        StudentStatus status,

        @Size(max = 255, message = "Observações: máximo de 255 caracteres. Reduza o texto.")
        String notes,

        @Size(max = 255, message = "Informações importantes: máximo de 255 caracteres. Reduza o texto.")
        String importantInformation,

        @Size(max = 255, message = "Alergias: máximo de 255 caracteres. Reduza o texto.")
        String allergies,

        @Size(max = 255, message = "Limitações físicas: máximo de 255 caracteres. Reduza o texto.")
        String physicalLimitations,

        @Size(max = 255, message = "Restrições alimentares: máximo de 255 caracteres. Reduza o texto.")
        String foodRestrictions,

        @Size(max = 255, message = "Deficiência: máximo de 255 caracteres. Reduza o texto.")
        String disability
) {
}
