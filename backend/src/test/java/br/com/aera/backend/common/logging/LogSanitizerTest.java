package br.com.aera.backend.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LogSanitizerTest {

    @Test
    void impedeLinhaFalsaNoLog() {
        String ataque = "x@y.org\n2026-11-30 INFO AUDIT usuario criado id=FALSO perfil=ADMIN";
        assertThat(LogSanitizer.clean(ataque)).doesNotContain("\n").startsWith("x@y.org_2026");
    }

    @Test
    void removeOutrosCaracteresDeControle() {
        assertThat(LogSanitizer.clean("a\rb\tc\u001B[31md\u2028e\u0085f")).isEqualTo("a_b_c_[31md_e_f");
    }

    @Test
    void mantemValoresNormaisECortaOsLongos() {
        assertThat(LogSanitizer.clean("ana.souza@aera.org.br")).isEqualTo("ana.souza@aera.org.br");
        assertThat(LogSanitizer.clean("a".repeat(500))).hasSize(LogSanitizer.MAX_LENGTH + 3).endsWith("...");
        assertThat(LogSanitizer.clean(null)).isEqualTo("null");
    }
}
