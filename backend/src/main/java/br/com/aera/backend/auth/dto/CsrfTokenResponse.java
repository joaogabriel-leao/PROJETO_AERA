package br.com.aera.backend.auth.dto;

/** Token CSRF que o frontend deve enviar no header indicado em toda requisicao de escrita. */
public record CsrfTokenResponse(String headerName, String token) {
}
