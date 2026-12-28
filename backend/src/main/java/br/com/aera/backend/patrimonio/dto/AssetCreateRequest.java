package br.com.aera.backend.patrimonio.dto;

import br.com.aera.backend.patrimonio.domain.AssetCondition;
import br.com.aera.backend.patrimonio.domain.AssetStatus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Dados recebidos na criacao de um item (POST /patrimonio).
 *
 * <p>As anotacoes de validacao sao verificadas automaticamente pelo Spring
 * quando o controller usa {@code @Valid}. Campos opcionais (ex.: supplier, location)
 * nao tem restricao de obrigatoriedade, mas tem limite de tamanho para
 * evitar entradas abusivas.</p>
 *
 * <p>Observacao: {@code code} e opcional aqui. Se nao vier, o service gera
 * automaticamente (ex.: PAT-0001).</p>
 */
public record AssetCreateRequest(
        @Size(max = 40, message = "Código: máximo de 40 caracteres. Reduza o texto ou deixe em branco para gerar automaticamente.")
        String code,

        @NotBlank(message = "Nome do item: campo obrigatório. Informe o nome do item.")
        @Size(max = 60, message = "Nome do item: máximo de 60 caracteres. Reduza o texto.")
        String name,

        @NotBlank(message = "Descrição: campo obrigatório. Descreva o item.")
        @Size(max = 255, message = "Descrição: máximo de 255 caracteres. Reduza o texto.")
        String description,

        @NotBlank(message = "Categoria: campo obrigatório. Selecione uma categoria.")
        @Size(max = 255, message = "Categoria: máximo de 255 caracteres. Reduza o texto.")
        String category,

        @NotNull(message = "Quantidade: campo obrigatório. Informe a quantidade (0 ou mais).")
        @PositiveOrZero(message = "Quantidade inválida: não pode ser negativa.")
        Integer quantity,

        @NotBlank(message = "Unidade: campo obrigatório. Selecione uma unidade.")
        @Size(max = 255, message = "Unidade: máximo de 255 caracteres. Reduza o texto.")
        String unit,

        @Size(max = 20, message = "Localização: máximo de 20 caracteres. Reduza o texto.")
        String location,

        @NotNull(message = "Estado de conservação: campo obrigatório. Selecione uma opção.")
        AssetCondition condition,

        @NotNull(message = "Situação: campo obrigatório. Selecione uma opção.")
        AssetStatus status,

        @NotNull(message = "Data de aquisição: campo obrigatório. Informe a data de aquisição do item.")
        LocalDate acquisitionDate,

        @PositiveOrZero(message = "Valor de aquisição inválido: não pode ser negativo.")
        @Digits(integer = 13, fraction = 2, message = "Valor de aquisição inválido: use até 2 casas decimais e no máximo 13 dígitos inteiros. Exemplo: 1234.50.")
        BigDecimal acquisitionValue,

        @Size(max = 60, message = "Fornecedor: máximo de 60 caracteres. Reduza o texto.")
        String supplier,

        @Size(max = 255, message = "Observações: máximo de 255 caracteres. Reduza o texto.")
        String notes,

        /** Id do patrocinador (doador). Opcional: vazio ou ausente significa sem patrocinador. */
        @Size(max = 36, message = "Patrocinador inválido. Escolha novamente na lista.")
        String sponsorId
) {
}
