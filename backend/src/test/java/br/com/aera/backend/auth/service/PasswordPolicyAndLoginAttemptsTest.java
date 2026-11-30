package br.com.aera.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.aera.backend.common.exception.ValidationFailedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PasswordPolicyAndLoginAttemptsTest {

    private final PasswordPolicy policy = new PasswordPolicy(12);

    @Test
    void aceitaFraseSenhaLonga() {
        assertThatCode(() -> policy.validate("cavalo correto bateria grampo", "ana@aera.org", "Ana Souza"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejeitaSenhasFracas() {
        assertThatThrownBy(() -> policy.validate("curta", "ana@aera.org", "Ana")).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> policy.validate("aaaaaaaaaaaaaa", "ana@aera.org", "Ana")).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> policy.validate("Administrador", "ana@aera.org", "Ana")).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> policy.validate("joaogabriel2026!", "joaogabriel@aera.org", "Joao")).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> policy.validate("minha senha mariana", "x@aera.org", "Mariana Lima")).isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> policy.validate("ç".repeat(40), "x@aera.org", "X")).isInstanceOf(ValidationFailedException.class);
    }

    @Test
    void bloqueioPorEmailExpiraComOTempo() {
        MutableClock clock = new MutableClock();
        LoginAttemptService attempts = new LoginAttemptService(3, 100, Duration.ofMinutes(15), clock);

        for (int i = 0; i < 3; i++) {
            attempts.loginFailed("Ana@AERA.org", "10.0.0.1");
        }
        assertThat(attempts.blockedFor("ana@aera.org", "10.0.0.2")).isPresent();

        clock.advance(Duration.ofMinutes(16));
        assertThat(attempts.blockedFor("ana@aera.org", "10.0.0.2")).isEmpty();
    }

    @Test
    void bloqueioPorIpPegaQuemTentaVariosEmails() {
        LoginAttemptService attempts = new LoginAttemptService(100, 3, Duration.ofMinutes(15), new MutableClock());
        attempts.loginFailed("a@x.org", "10.0.0.9");
        attempts.loginFailed("b@x.org", "10.0.0.9");
        attempts.loginFailed("c@x.org", "10.0.0.9");
        assertThat(attempts.blockedFor("d@x.org", "10.0.0.9")).isPresent();
        assertThat(attempts.blockedFor("d@x.org", "10.0.0.10")).isEmpty();
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
