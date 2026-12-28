package br.com.aera.backend.patrimonio.dto;

import br.com.aera.backend.patrimonio.domain.AssetCondition;
import br.com.aera.backend.patrimonio.domain.AssetStatus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Dados recebidos na atualizacao parcial de um item (PATCH /patrimonio/{id}).
 *
 * <p>Todos os campos sao opcionais: somente os que vierem preenchidos
 * (nao nulos) serao aplicados. Os demais permanecem com o valor atual.
 * Os limites de tamanho (@Size) protegem contra entradas abusivas.</p>
 */
public record AssetUpdateRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "Nome do item: não pode ficar em branco.")
        @Size(max = 60, message = "Nome do item: máximo de 60 caracteres. Reduza o texto.")
        String name,

        @Pattern(regexp = "(?s).*\\S.*", message = "Descrição: não pode ficar em branco.")
        @Size(max = 255, message = "Descrição: máximo de 255 caracteres. Reduza o texto.")
        String description,

        @Size(max = 255, message = "Categoria: máximo de 255 caracteres. Reduza o texto.")
        String category,

        @PositiveOrZero(message = "Quantidade inválida: não pode ser negativa.")
        Integer quantity,

        @Size(max = 255, message = "Unidade: máximo de 255 caracteres. Reduza o texto.")
        String unit,

        @Size(max = 20, message = "Localização: máximo de 20 caracteres. Reduza o texto.")
        String location,

        AssetCondition condition,
        AssetStatus status,
        LocalDate acquisitionDate,

        @PositiveOrZero(message = "Valor de aquisição inválido: não pode ser negativo.")
        @Digits(integer = 13, fraction = 2, message = "Valor de aquisição inválido: use até 2 casas decimais e no máximo 13 dígitos inteiros. Exemplo: 1234.50.")
        BigDecimal acquisitionValue,

        @Size(max = 60, message = "Fornecedor: máximo de 60 caracteres. Reduza o texto.")
        String supplier,

        @Size(max = 255, message = "Observações: máximo de 255 caracteres. Reduza o texto.")
        String notes,

        /** true arquiva o item; false o desarquiva. Ausente = nao altera. */
        Boolean archived,

        /** Id do patrocinador. Vazio remove o vinculo; ausente (null) = nao altera. */
        @Size(max = 36, message = "Patrocinador inválido. Escolha novamente na lista.")
        String sponsorId
) {
}
