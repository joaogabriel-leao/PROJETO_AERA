package br.com.aera.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import br.com.aera.backend.auth.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;

class AdminBootstrapTest {

    private static final String PASSWORD = "girassol azul na praia de domingo";

    private final AppUserRepository repository = mock(AppUserRepository.class);

    private AdminBootstrap bootstrap(String password, boolean generate, boolean requireChange) {
        return new AdminBootstrap(repository, NoOpPasswordEncoder.getInstance(), new PasswordPolicy(12),
                "Coordenacao@AERA.org.br", password, "Maria Souza", generate, requireChange);
    }

    private AppUser savedAdmin() {
        ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void emProducaoExigeTrocaDeSenhaDoPrimeiroAdmin() {
        bootstrap(PASSWORD, false, true).run(null);

        AppUser admin = savedAdmin();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.getEmail()).isEqualTo("coordenacao@aera.org.br");
        assertThat(admin.isMustChangePassword()).isTrue();
    }

    @Test
    void emDevComSenhaDefinidaNaoExigeTroca() {
        bootstrap(PASSWORD, true, false).run(null);
        assertThat(savedAdmin().isMustChangePassword()).isFalse();
    }

    @Test
    void senhaGeradaSempreExigeTroca() {
        bootstrap("", true, false).run(null);
        assertThat(savedAdmin().isMustChangePassword()).isTrue();
    }

    @Test
    void naoFazNadaSeJaExistemUsuarios() {
        when(repository.count()).thenReturn(1L);
        bootstrap(PASSWORD, false, true).run(null);
        verify(repository, never()).save(any());
    }

    @Test
    void emProducaoSemSenhaNaoSobe() {
        assertThatThrownBy(() -> bootstrap("", false, true).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_ADMIN_PASSWORD");
    }
}
