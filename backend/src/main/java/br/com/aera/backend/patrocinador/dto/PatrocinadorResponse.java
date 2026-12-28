package br.com.aera.backend.patrocinador.dto;

import br.com.aera.backend.patrocinador.domain.Patrocinador;
import java.util.UUID;

/** Formato de saida de um patrocinador na API (campos espelhados em types/index.ts). */
public record PatrocinadorResponse(
        UUID id,
        String name,
        String cnpj,
        String contactName,
        String phone,
        String email,
        String address,
        String notes
) {

    /** Converte a entidade em DTO de resposta. */
    public static PatrocinadorResponse from(Patrocinador patrocinador) {
        return new PatrocinadorResponse(
                patrocinador.getId(),
                patrocinador.getName(),
                patrocinador.getCnpj(),
                patrocinador.getContactName(),
                patrocinador.getPhone(),
                patrocinador.getEmail(),
                patrocinador.getAddress(),
                patrocinador.getNotes()
        );
    }
}
