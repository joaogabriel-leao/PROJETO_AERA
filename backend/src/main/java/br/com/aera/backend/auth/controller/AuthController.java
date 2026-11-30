package br.com.aera.backend.auth.controller;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.dto.ChangePasswordRequest;
import br.com.aera.backend.auth.dto.CsrfTokenResponse;
import br.com.aera.backend.auth.dto.CurrentUserResponse;
import br.com.aera.backend.auth.dto.LoginRequest;
import br.com.aera.backend.auth.security.AppUserDetails;
import br.com.aera.backend.auth.service.EmailNormalizer;
import br.com.aera.backend.auth.service.LoginAttemptService;
import br.com.aera.backend.auth.service.UserService;
import br.com.aera.backend.common.exception.ErrorResponse;
import br.com.aera.backend.common.logging.LogSanitizer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Autenticacao em /api/auth.
 *
 * <ul>
 *   <li>GET  /auth/csrf  : token CSRF para requisicoes de escrita (publico).</li>
 *   <li>POST /auth/login : e-mail + senha; cria a sessao (cookie HttpOnly).</li>
 *   <li>GET  /auth/me    : usuario logado (401 se nao houver sessao).</li>
 *   <li>PATCH /auth/senha: troca da propria senha.</li>
 *   <li>POST /auth/logout: tratado pelo Spring Security (ver SecurityConfig).</li>
 * </ul>
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final String INVALID_CREDENTIALS = "E-mail ou senha invalidos.";

    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final SecurityContextRepository contextRepository;
    private final LoginAttemptService loginAttempts;
    private final UserService userService;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(AuthenticationManager authenticationManager,
                          SessionAuthenticationStrategy sessionStrategy,
                          SecurityContextRepository contextRepository,
                          LoginAttemptService loginAttempts,
                          UserService userService) {
        this.authenticationManager = authenticationManager;
        this.sessionStrategy = sessionStrategy;
        this.contextRepository = contextRepository;
        this.loginAttempts = loginAttempts;
        this.userService = userService;
    }

    /**
     * O token so pode ser lido por paginas da mesma origem ou de origens
     * liberadas no CORS; um site malicioso nao consegue ler esta resposta.
     */
    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(CsrfToken token) {
        return new CsrfTokenResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest body,
                                   HttpServletRequest request, HttpServletResponse response) {
        String email = EmailNormalizer.normalize(body.email());
        String ip = request.getRemoteAddr();

        Optional<Duration> blocked = loginAttempts.blockedFor(email, ip);
        if (blocked.isPresent()) {
            log.warn("Login bloqueado temporariamente email={} ip={}", LogSanitizer.clean(email), LogSanitizer.clean(ip));
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, blocked.get().toSeconds())))
                    .body(ErrorResponse.of(429, HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                            "Muitas tentativas de login. Aguarde alguns minutos e tente novamente."));
        }

        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, body.password()));
        } catch (AuthenticationException e) {
            loginAttempts.loginFailed(email, ip);
            log.warn("Falha de login email={} ip={}", LogSanitizer.clean(email), LogSanitizer.clean(ip));
            // Mesma mensagem para e-mail inexistente, senha errada ou conta inativa.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of(401, HttpStatus.UNAUTHORIZED.getReasonPhrase(), INVALID_CREDENTIALS));
        }

        loginAttempts.loginSucceeded(email);
        startSession(auth, request, response);
        AppUser user = userService.recordLogin(((AppUserDetails) auth.getPrincipal()).getId());
        log.info("Login realizado usuario={} ip={}", user.getId(), LogSanitizer.clean(ip));
        return ResponseEntity.ok(CurrentUserResponse.from(user));
    }

    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal AppUserDetails principal) {
        return CurrentUserResponse.from(userService.getActive(principal.getId()));
    }

    /**
     * Troca a propria senha. Todas as outras sessoes do usuario sao
     * derrubadas; a sessao atual e renovada (novo ID e novo token CSRF).
     */
    @PatchMapping("/senha")
    public CurrentUserResponse changePassword(@AuthenticationPrincipal AppUserDetails principal,
                                              @Valid @RequestBody ChangePasswordRequest body,
                                              HttpServletRequest request, HttpServletResponse response) {
        AppUser user = userService.changeOwnPassword(principal.getId(), body.currentPassword(), body.newPassword());
        AppUserDetails refreshed = AppUserDetails.forSession(user);
        startSession(UsernamePasswordAuthenticationToken.authenticated(refreshed, null, refreshed.getAuthorities()),
                request, response);
        return CurrentUserResponse.from(user);
    }

    private void startSession(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        // Novo ID de sessao (contra session fixation) e novo token CSRF.
        sessionStrategy.onAuthentication(auth, request, response);
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(auth);
        contextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
    }
}
