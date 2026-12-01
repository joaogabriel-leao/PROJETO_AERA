package br.com.aera.backend.instituicao.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Dados cadastrais da instituicao.
 *
 * <p>Existe uma unica linha, com id fixo {@link #REGISTRO_UNICO}: a tela de
 * configuracoes sempre le e grava esse registro.</p>
 */
@Entity
@Table(name = "instituicao")
public class Instituicao {

    public static final long REGISTRO_UNICO = 1L;

    @Id
    @Column(nullable = false, updatable = false)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    /** Somente os 14 digitos, sem pontuacao. */
    @Column(length = 14)
    private String cnpj;

    @Column(length = 20)
    private String phone;

    @Column(length = 255)
    private String email;

    @Column(length = 255)
    private String address;

    protected Instituicao() {
    }

    public Instituicao(Long id) {
        this.id = id;
    }

    public void atualizar(String name, String cnpj, String phone, String email, String address) {
        this.name = name;
        this.cnpj = cnpj;
        this.phone = phone;
        this.email = email;
        this.address = address;
    }

    public String getName() {
        return name;
    }

    public String getCnpj() {
        return cnpj;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getAddress() {
        return address;
    }
}
