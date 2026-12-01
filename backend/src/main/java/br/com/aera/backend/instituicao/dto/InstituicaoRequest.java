package br.com.aera.backend.instituicao.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo de PUT /api/instituicao. Campos opcionais vazios sao gravados como nulos.
 * O CNPJ aceita com ou sem pontuacao; o servico valida os 14 digitos.
 */
public record InstituicaoRequest(
        @NotBlank(message = "Informe o nome da instituicao.")
        @Size(max = 120, message = "O nome deve ter no maximo 120 caracteres.") String name,
        @Size(max = 18, message = "CNPJ invalido.") String cnpj,
        @Size(max = 20, message = "Telefone invalido.") String phone,
        @Email(message = "E-mail invalido.") @Size(max = 255, message = "E-mail invalido.") String email,
        @Size(max = 255, message = "O endereco deve ter no maximo 255 caracteres.") String address
) {
}
