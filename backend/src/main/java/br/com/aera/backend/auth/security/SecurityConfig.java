package br.com.aera.backend.auth.security;

import br.com.aera.backend.auth.domain.UserRole;
import br.com.aera.backend.auth.repository.AppUserRepository;
import jakarta.servlet.DispatcherType;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.MvcRequestMatcher;
import org.springframework.web.servlet.handler.HandlerMappingIntrospector;

/**
 * Configuracao central de seguranca: autenticacao por SESSAO (cookie
 * HttpOnly) + autorizacao por PERFIL.
 *
 * <h2>Matriz de acesso</h2>
 * <pre>
 *  Modulo          | ADMIN | SECRETARIA | FINANCEIRO
 *  ----------------+-------+------------+-----------
 *  /alunos  (GET)  |  sim  |    sim     |   sim
 *  /alunos  (escr.)|  sim  |    sim     |   nao
 *  /patrimonio     |  sim  |    sim     |   nao
 *  /financeiro     |  sim  |    nao     |   sim
 *  /usuarios       |  sim  |    nao     |   nao
 * </pre>
 *
 * <p>Qualquer rota que nao esteja listada abaixo e NEGADA (denyAll). Ao
 * criar um endpoint novo, adicione a regra dele aqui; esquecer nao abre um
 * buraco, apenas retorna 403 ate a regra existir.</p>
 *
 * <p>Os caminhos sao relativos ao context-path ({@code /api}).</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String CSRF_HEADER = "X-XSRF-TOKEN";

    private static final String ADMIN = UserRole.ADMIN.name();
    private static final String SECRETARIA = UserRole.SECRETARIA.name();
    private static final String FINANCEIRO = UserRole.FINANCEIRO.name();

    @Bean
    @Order(2)
    public SecurityFilterChain apiSecurity(
            HttpSecurity http,
            HandlerMappingIntrospector introspector,
            CsrfTokenRepository csrfTokenRepository,
            SecurityContextRepository securityContextRepository,
            SecurityErrorWriter errorWriter,
            AppUserRepository userRepository) throws Exception {

        // Matchers do Spring MVC: casam exatamente as mesmas URLs que os
        // controllers (evita divergencias como "/alunos/" x "/alunos").
        MvcRequestMatcher.Builder mvc = new MvcRequestMatcher.Builder(introspector);

        http
            .cors(Customizer.withDefaults())
            // CSRF ligado: obrigatorio quando a autenticacao e por cookie.
            // O token fica na sessao e o frontend o obtem em GET /auth/csrf.
            .csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository))
            .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            // Sem formulario HTML nem Basic Auth: o login e via JSON (AuthController).
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .logout(logout -> logout
                    .logoutRequestMatcher(mvc.pattern(HttpMethod.POST, "/auth/logout"))
                    .invalidateHttpSession(true)
                    .clearAuthentication(true)
                    .deleteCookies("JSESSIONID")
                    .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
            .authorizeHttpRequests(auth -> auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers(mvc.pattern("/error")).permitAll()
                    .requestMatchers(mvc.pattern(HttpMethod.GET, "/auth/csrf")).permitAll()
                    .requestMatchers(mvc.pattern(HttpMethod.POST, "/auth/login")).permitAll()
                    .requestMatchers(mvc.pattern("/auth/**")).authenticated()

                    .requestMatchers(mvc.pattern("/usuarios/**")).hasRole(ADMIN)

                    .requestMatchers(mvc.pattern(HttpMethod.GET, "/alunos/**")).hasAnyRole(ADMIN, SECRETARIA, FINANCEIRO)
                    .requestMatchers(mvc.pattern("/alunos/**")).hasAnyRole(ADMIN, SECRETARIA)

                    .requestMatchers(mvc.pattern("/patrimonio/**")).hasAnyRole(ADMIN, SECRETARIA)

                    .requestMatchers(mvc.pattern("/financeiro/**")).hasAnyRole(ADMIN, FINANCEIRO)

                    .requestMatchers(mvc.pattern(HttpMethod.GET, "/visao-geral")).authenticated()

                    .anyRequest().denyAll())
            .exceptionHandling(ex -> ex
                    // 401 em JSON (sem redirecionar para pagina de login).
                    .authenticationEntryPoint((request, response, e) -> errorWriter.write(response,
                            HttpStatus.UNAUTHORIZED.value(), HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                            "Sessao expirada ou inexistente. Faca login novamente."))
                    // 403 em JSON. Falha de CSRF ganha codigo proprio para o frontend renovar o token.
                    .accessDeniedHandler((request, response, e) -> {
                        if (e instanceof CsrfException) {
                            errorWriter.write(response, HttpStatus.FORBIDDEN.value(), SecurityErrorWriter.CSRF_INVALID,
                                    "Token de seguranca ausente ou expirado. Tente novamente.");
                        } else {
                            errorWriter.write(response, HttpStatus.FORBIDDEN.value(),
                                    HttpStatus.FORBIDDEN.getReasonPhrase(),
                                    "Voce nao tem permissao para acessar este recurso.");
                        }
                    }))
            .headers(headers -> headers
                    // A API so devolve JSON: nada de scripts, frames ou recursos externos.
                    .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                    .referrerPolicy(ref -> ref.policy(ReferrerPolicy.NO_REFERRER))
                    .frameOptions(frame -> frame.deny()))
            .addFilterBefore(new SessionValidationFilter(userRepository, errorWriter), AuthorizationFilter.class);

        return http.build();
    }

    /**
     * Console do H2: existe apenas quando {@code spring.h2.console.enabled=true}
     * (somente no profile dev) e exige um ADMIN logado.
     */
    @Bean
    @Order(1)
    @ConditionalOnProperty(name = "spring.h2.console.enabled", havingValue = "true")
    public SecurityFilterChain h2ConsoleSecurity(HttpSecurity http, SecurityErrorWriter errorWriter) throws Exception {
        http
            .securityMatcher(PathRequest.toH2Console())
            .authorizeHttpRequests(auth -> auth.anyRequest().hasRole(ADMIN))
            // O console usa frames e formularios proprios, sem token CSRF.
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, e) -> errorWriter.write(
                    response, 401, "Unauthorized", "Faca login como ADMIN no frontend antes de abrir o console do H2.")));
        return http.build();
    }

    /**
     * BCrypt com custo 12 (~0,2 s por verificacao: imperceptivel no login e
     * caro para quem tenta adivinhar senhas). O formato "delegating" guarda o
     * algoritmo junto do hash ({bcrypt}...), permitindo trocar de algoritmo no
     * futuro sem invalidar as senhas existentes.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder("bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(12)));
    }

    @Bean
    public AuthenticationManager authenticationManager(AppUserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        // Nao diferenciar "usuario nao existe" de "senha errada".
        provider.setHideUserNotFoundExceptions(true);
        ProviderManager manager = new ProviderManager(provider);
        manager.setEraseCredentialsAfterAuthentication(true);
        return manager;
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        HttpSessionCsrfTokenRepository repository = new HttpSessionCsrfTokenRepository();
        repository.setHeaderName(CSRF_HEADER);
        return repository;
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new DelegatingSecurityContextRepository(
                new RequestAttributeSecurityContextRepository(),
                new HttpSessionSecurityContextRepository());
    }

    /**
     * Executado no login: troca o ID da sessao (contra session fixation) e
     * gera um novo token CSRF.
     */
    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository)));
    }
}
