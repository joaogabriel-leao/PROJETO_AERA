package br.com.aera.backend.auth.domain;

/**
 * Perfis de acesso do sistema.
 *
 * <p>A matriz de permissoes (quem acessa cada modulo) fica centralizada em
 * {@code SecurityConfig}. Resumo:</p>
 * <ul>
 *   <li>ADMIN: acesso total, inclusive gestao de usuarios.</li>
 *   <li>SECRETARIA: alunos e patrimonio (leitura e escrita).</li>
 *   <li>FINANCEIRO: financeiro (leitura e escrita) e alunos (somente leitura).</li>
 * </ul>
 */
public enum UserRole {
    ADMIN,
    SECRETARIA,
    FINANCEIRO;

    /** Nome da authority usada pelo Spring Security (prefixo ROLE_). */
    public String authority() {
        return "ROLE_" + name();
    }
}
