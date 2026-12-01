package br.com.aera.backend.instituicao.dto;

import br.com.aera.backend.instituicao.domain.Instituicao;

/** Dados da instituicao. Campos ainda nao preenchidos chegam como null. */
public record InstituicaoResponse(String name, String cnpj, String phone, String email, String address) {

    public static InstituicaoResponse from(Instituicao instituicao) {
        return new InstituicaoResponse(instituicao.getName(), instituicao.getCnpj(), instituicao.getPhone(),
                instituicao.getEmail(), instituicao.getAddress());
    }

    public static InstituicaoResponse vazio() {
        return new InstituicaoResponse(null, null, null, null, null);
    }
}
