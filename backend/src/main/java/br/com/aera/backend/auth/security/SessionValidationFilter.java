package br.com.aera.backend.auth.security;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Revalida a sessao contra o banco em toda requisicao autenticada.
 *
 * <p>Sem isso, um usuario desativado (ou que perdeu um perfil) continuaria
 * com acesso ate a sessao expirar. Com ~15 usuarios, a consulta por id e
 * barata. Tambem bloqueia o uso do sistema enquanto o usuario nao trocar
 * uma senha temporaria.</p>
 *
 * <p>Nao e um {@code @Component} de proposito: se fosse, o Spring Boot o
 * registraria tambem como filtro comum, fora da cadeia de seguranca.</p>
 */
public class SessionValidationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SessionValidationFilter.class);

    /** Rotas liberadas enquanto a troca de senha estiver pendente. */
    private static final Set<String> ALLOWED_WHILE_PASSWORD_CHANGE_REQUIRED =
            Set.of("/auth/me", "/auth/senha", "/auth/csrf", "/auth/logout", "/error");

    private final AppUserRepository repository;
    private final SecurityErrorWriter errorWriter;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public SessionValidationFilter(AppUserRepository repository, SecurityErrorWriter errorWriter) {
        this.repository = repository;
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = contextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails principal) {
            Optional<AppUser> user = repository.findById(principal.getId());
            if (user.isEmpty() || !user.get().isActive()
                    || user.get().getSessionVersion() != principal.getSessionVersion()) {
                log.info("Sessao encerrada: usuario {} desativado ou com credenciais/perfil alterados",
                        principal.getId());
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                // Sem autenticacao, as regras do SecurityConfig respondem 401.
                contextHolder.clearContext();
            } else if (user.get().isMustChangePassword() && !isAllowedWhilePasswordChangeRequired(request)) {
                errorWriter.write(response, HttpServletResponse.SC_FORBIDDEN,
                        SecurityErrorWriter.PASSWORD_CHANGE_REQUIRED,
                        "Troque a sua senha temporaria para continuar.");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean isAllowedWhilePasswordChangeRequired(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return ALLOWED_WHILE_PASSWORD_CHANGE_REQUIRED.contains(path);
    }
}
