package br.com.aera.backend.auth.security;

import br.com.aera.backend.auth.repository.AppUserRepository;
import br.com.aera.backend.auth.service.EmailNormalizer;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carrega o usuario pelo e-mail durante o login.
 *
 * <p>Usuario inativo e tratado como inexistente. Assim o Spring executa o
 * mesmo caminho (inclusive o calculo de hash "falso" contra ataques de tempo)
 * e a resposta nao revela se a conta existe ou esta desativada.</p>
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository repository;

    public AppUserDetailsService(AppUserRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return repository.findByEmail(EmailNormalizer.normalize(email))
                .filter(user -> user.isActive())
                .map(AppUserDetails::forAuthentication)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciais invalidas."));
    }
}
