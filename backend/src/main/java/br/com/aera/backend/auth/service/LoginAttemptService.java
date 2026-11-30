package br.com.aera.backend.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Protecao contra forca bruta no login.
 *
 * <ul>
 *   <li>Por e-mail: apos {@code max-attempts} falhas seguidas, bloqueia
 *       aquele e-mail por {@code lock-duration} (protege uma conta especifica).</li>
 *   <li>Por IP: limite maior, para quem tenta varios e-mails a partir da
 *       mesma maquina.</li>
 * </ul>
 *
 * <p>O bloqueio e temporario de proposito: um bloqueio permanente deixaria
 * qualquer pessoa "trancar" a conta de um colega so errando a senha dele.</p>
 *
 * <p>Os contadores ficam em memoria: suficiente para uma unica instancia do
 * backend. Com varias instancias, mover para um armazenamento compartilhado
 * (ex.: Redis ou tabela no banco).</p>
 */
@Service
public class LoginAttemptService {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxAttemptsPerEmail;
    private final int maxAttemptsPerIp;
    private final Duration lockDuration;
    private final Clock clock;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService(
            @Value("${app.security.login.max-attempts:5}") int maxAttemptsPerEmail,
            @Value("${app.security.login.max-attempts-per-ip:30}") int maxAttemptsPerIp,
            @Value("${app.security.login.lock-duration:15m}") Duration lockDuration) {
        this(maxAttemptsPerEmail, maxAttemptsPerIp, lockDuration, Clock.systemUTC());
    }

    LoginAttemptService(int maxAttemptsPerEmail, int maxAttemptsPerIp, Duration lockDuration, Clock clock) {
        this.maxAttemptsPerEmail = maxAttemptsPerEmail;
        this.maxAttemptsPerIp = maxAttemptsPerIp;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    /** Se bloqueado, retorna quanto tempo falta para liberar. */
    public Optional<Duration> blockedFor(String email, String ip) {
        Instant now = clock.instant();
        return remaining(emailKey(email), now).or(() -> remaining(ipKey(ip), now));
    }

    public void loginFailed(String email, String ip) {
        Instant now = clock.instant();
        if (attempts.size() > MAX_TRACKED_KEYS) {
            attempts.values().removeIf(a -> a.isExpired(now, lockDuration));
        }
        register(emailKey(email), maxAttemptsPerEmail, now);
        register(ipKey(ip), maxAttemptsPerIp, now);
    }

    public void loginSucceeded(String email) {
        attempts.remove(emailKey(email));
    }

    /** Uso exclusivo de testes. */
    public void reset() {
        attempts.clear();
    }

    private void register(String key, int max, Instant now) {
        attempts.compute(key, (k, current) -> {
            Attempts a = (current == null || current.isExpired(now, lockDuration)) ? new Attempts() : current;
            a.failures++;
            a.lastFailure = now;
            if (a.failures >= max) {
                a.lockedUntil = now.plus(lockDuration);
            }
            return a;
        });
    }

    private Optional<Duration> remaining(String key, Instant now) {
        Attempts a = attempts.get(key);
        if (a == null || a.lockedUntil == null || !a.lockedUntil.isAfter(now)) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(now, a.lockedUntil));
    }

    private static String emailKey(String email) {
        return "email:" + EmailNormalizer.normalize(email);
    }

    private static String ipKey(String ip) {
        return "ip:" + ip;
    }

    private static final class Attempts {
        int failures;
        Instant lastFailure;
        Instant lockedUntil;

        /** Sem falhas recentes e sem bloqueio ativo: o contador zera. */
        boolean isExpired(Instant now, Duration window) {
            boolean lockOver = lockedUntil == null || !lockedUntil.isAfter(now);
            return lockOver && lastFailure != null && lastFailure.plus(window).isBefore(now);
        }
    }
}
