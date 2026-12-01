package br.com.aera.backend.alunos.integration;

/** Deliberadamente nao inclui corpo HTTP, URL, token ou causa com dados externos. */
public class SheetsAccessException extends RuntimeException {
    public SheetsAccessException() {
        super("Falha ao acessar Google Sheets.");
    }
}
