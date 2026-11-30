package br.com.aera.backend.auth.service;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import br.com.aera.backend.auth.repository.AppUserRepository;
import java.security.SecureRandom;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria o primeiro administrador quando o banco nao tem nenhum usuario.
 *
 * <ul>
 *   <li>Com APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD definidos: usa esses valores.
 *       Com {@code require-password-change=true} (padrao, e sempre em prod), a
 *       senha vale so para o primeiro acesso: o admin e obrigado a cria a
 *       propria senha. Assim, quem configurou o servidor nao fica sabendo a
 *       senha definitiva do administrador.</li>
 *   <li>Sem senha definida e {@code generate-if-missing=true} (so em dev):
 *       gera uma senha aleatoria, mostra UMA vez no log e exige troca no
 *       primeiro acesso.</li>
 *   <li>Sem senha definida em producao: a aplicacao NAO sobe (falha rapida),
 *       porque ninguem conseguiria entrar no sistema.</li>
 * </ul>
 *
 * <p>Nao ha senha padrao no codigo: uma senha fixa no repositorio seria
 * conhecida por qualquer pessoa com acesso ao GitHub.</p>
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final String email;
    private final String password;
    private final String name;
    private final boolean generateIfMissing;
    private final boolean requirePasswordChange;

    public AdminBootstrap(
            AppUserRepository repository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            @Value("${app.security.bootstrap-admin.email:}") String email,
            @Value("${app.security.bootstrap-admin.password:}") String password,
            @Value("${app.security.bootstrap-admin.name:Administrador}") String name,
            @Value("${app.security.bootstrap-admin.generate-if-missing:false}") boolean generateIfMissing,
            @Value("${app.security.bootstrap-admin.require-password-change:true}") boolean requirePasswordChange) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.email = EmailNormalizer.normalize(email);
        this.password = password;
        this.name = name;
        this.generateIfMissing = generateIfMissing;
        this.requirePasswordChange = requirePasswordChange;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        if (email.isBlank()) {
            throw new IllegalStateException(
                    "Nenhum usuario cadastrado. Defina APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD para criar o primeiro administrador.");
        }

        String adminPassword = password;
        boolean generated = false;
        if (adminPassword == null || adminPassword.isBlank()) {
            if (!generateIfMissing) {
                throw new IllegalStateException(
                        "Nenhum usuario cadastrado. Defina APP_ADMIN_PASSWORD para criar o primeiro administrador.");
            }
            adminPassword = randomPassword();
            generated = true;
        } else {
            passwordPolicy.validate(adminPassword, email, name);
        }

        AppUser admin = new AppUser();
        admin.setName(name);
        admin.setEmail(email);
        admin.setRole(UserRole.ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        // Senha gerada: sempre temporaria. Senha do ambiente: temporaria por padrao.
        admin.setMustChangePassword(generated || requirePasswordChange);
        repository.save(admin);

        if (generated) {
            // Somente em dev (generate-if-missing=true). Troca obrigatoria no 1o acesso.
            log.warn("""

                    ============================================================
                    Administrador inicial criado (APENAS DESENVOLVIMENTO)
                      e-mail: {}
                      senha temporaria: {}
                    A troca de senha sera exigida no primeiro acesso.
                    Para uma senha fixa em dev, defina APP_ADMIN_PASSWORD.
                    ============================================================""", email, adminPassword);
        } else {
            log.info("Administrador inicial criado para {} (troca de senha no primeiro acesso: {})",
                    email, requirePasswordChange ? "obrigatoria" : "nao exigida");
        }
    }

    private static String randomPassword() {
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
