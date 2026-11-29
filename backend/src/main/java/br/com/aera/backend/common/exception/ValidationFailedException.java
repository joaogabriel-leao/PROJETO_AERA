package br.com.aera.backend.common.exception;

/**
 * Regra de preenchimento violada (ex.: responsavel obrigatorio para menor de idade).
 * Resulta em 400 Bad Request; a mensagem e exibida ao usuario.
 */
public class ValidationFailedException extends RuntimeException {

    public ValidationFailedException(String message) {
        super(message);
    }
}
