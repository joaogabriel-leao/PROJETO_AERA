package br.com.aera.backend.alunos.integration;

/** CLI opcional, sem iniciar Spring, scheduler ou banco; consulta apenas metadados e linha 1. */
public final class SheetsSchemaInspector {
    private SheetsSchemaInspector() { }

    public static void main(String[] args) {
        try {
            var client = SheetsIntegrationConfig.client(System.getenv("GOOGLE_APPLICATION_CREDENTIALS"),
                    System.getenv("AERA_ALUNOS_SHEETS_SPREADSHEET_ID"),
                    Integer.parseInt(System.getenv("AERA_ALUNOS_SHEETS_SHEET_ID")));
            var schema = client.inspect();
            System.out.println("Aba: " + safe(schema.title()));
            for (String header : schema.headers()) System.out.println("Cabecalho: " + safe(header));
            new SheetRowMapper(schema.headers());
            System.out.println("Mapeamento dos cabecalhos: compativel.");
        } catch (Exception ex) {
            System.err.println("Falha na inspecao. Verifique configuracao externa e acesso de leitura.");
            System.exit(1);
        }
    }

    private static String safe(String text) { return text.replaceAll("[\\p{Cntrl}]", " "); }
}
