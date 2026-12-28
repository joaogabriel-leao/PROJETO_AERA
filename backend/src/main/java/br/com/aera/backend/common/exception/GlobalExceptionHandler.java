package br.com.aera.backend.common.exception;

import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Tratamento global de erros da API.
 *
 * <p>Converte excecoes em respostas JSON padronizadas no formato
 * {@link ErrorResponse}, cujo campo {@code message} e lido pelo frontend
 * para exibir o erro ao usuario.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Recurso inexistente -> 404 Not Found. */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /** Regra de negocio violada (ex.: codigo duplicado) -> 409 Conflict. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    /** Falha de validacao dos DTOs (@Valid) -> 400 Bad Request. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        // Junta todas as mensagens (uma por linha) para o usuario corrigir tudo de uma vez.
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .distinct()
                .collect(Collectors.joining("\n"));
        if (message.isBlank()) {
            message = "Dados invalidos na requisicao.";
        }
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /** Regra de preenchimento violada (ex.: responsavel de menor de idade) -> 400. */
    @ExceptionHandler(ValidationFailedException.class)
    public ResponseEntity<ErrorResponse> handleValidationFailed(ValidationFailedException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * Parametro de tipo invalido (ex.: ?status=XPTO que nao existe no enum)
     * -> 400 Bad Request.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String message = "Valor invalido para o parametro '" + ex.getName() + "'.";
        return build(HttpStatus.BAD_REQUEST, message);
    }

    /** Corpo JSON ausente ou malformado (ex.: enum invalido no body) -> 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        return build(HttpStatus.BAD_REQUEST,
                "Corpo da requisicao ausente ou em formato invalido.");
    }

    /**
     * Violacao de integridade no banco (ex.: CNPJ duplicado cadastrado ao mesmo tempo por
     * dois usuarios, ou exclusao de registro em uso) -> 409 com motivo legivel.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        return build(HttpStatus.CONFLICT,
                "Não foi possível concluir: este registro conflita com outro já existente ou está em uso. "
                        + "Atualize a página e tente novamente.");
    }

    /** Qualquer outra excecao nao prevista -> 500 Internal Server Error. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocorreu um erro inesperado no servidor.");
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message) {
        ErrorResponse body = ErrorResponse.of(status.value(), status.getReasonPhrase(), message);
        return ResponseEntity.status(status).body(body);
    }
}
