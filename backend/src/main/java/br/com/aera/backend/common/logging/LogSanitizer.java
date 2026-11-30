package br.com.aera.backend.common.logging;

/**
 * Prepara valores vindos do usuario para irem ao log com seguranca.
 *
 * <p>Sem isso, alguem pode enviar, por exemplo, um "e-mail" com quebra de
 * linha e criar no log uma linha falsa (ex.: "AUDIT usuario criado ...
 * perfil=ADMIN"), atrapalhando uma investigacao. Isso se chama "log
 * forging" (OWASP / CWE-117).</p>
 *
 * <p>Use sempre que for logar algo digitado pelo usuario ou recebido na
 * requisicao. IDs (UUID) e enums nao precisam.</p>
 */
public final class LogSanitizer {

    static final int MAX_LENGTH = 100;

    private LogSanitizer() {
    }

    /**
     * Troca caracteres de controle (quebras de linha, tab, ESC de cores do
     * terminal etc.) por '_' e corta valores muito longos.
     */
    public static String clean(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder out = new StringBuilder(Math.min(value.length(), MAX_LENGTH + 3));
        for (int i = 0; i < value.length() && out.length() < MAX_LENGTH; i++) {
            char ch = value.charAt(i);
            boolean control = Character.isISOControl(ch)
                    || ch == '\u2028' || ch == '\u2029' || ch == '\u0085';
            out.append(control ? '_' : ch);
        }
        if (value.length() > MAX_LENGTH) {
            out.append("...");
        }
        return out.toString();
    }
}
