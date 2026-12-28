package br.com.aera.backend.patrocinador.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Dados recebidos na atualizacao parcial de um patrocinador (PATCH /patrocinadores/{id}).
 * Campo omitido (null) nao muda. Texto opcional enviado em branco limpa o campo.
 */
public record PatrocinadorUpdateRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "Nome da empresa: não pode ficar em branco.")
        @Size(max = 120, message = "Nome da empresa: máximo de 120 caracteres. Reduza o texto.")
        String name,

        @Size(max = 18, message = "CNPJ inválido. Informe os 14 dígitos.")
        String cnpj,

        @Size(max = 100, message = "Responsável: máximo de 100 caracteres. Reduza o texto.")
        String contactName,

        @Size(max = 30, message = "Telefone: máximo de 30 caracteres. Reduza o texto.")
        String phone,

        @Email(message = "E-mail inválido.")
        @Size(max = 255, message = "E-mail: máximo de 255 caracteres. Reduza o texto.")
        String email,

        @Size(max = 255, message = "Endereço: máximo de 255 caracteres. Reduza o texto.")
        String address,

        @Size(max = 255, message = "Observações: máximo de 255 caracteres. Reduza o texto.")
        String notes
) {
}
