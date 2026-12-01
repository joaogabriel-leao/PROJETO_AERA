package br.com.aera.backend.alunos.integration;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.client.RestClient;

/** Usa GET values.get, que aceita spreadsheets.readonly, resolvendo o titulo pelo gid. */
public class SheetsClient {
    @FunctionalInterface
    public interface TokenProvider { String token() throws Exception; }

    private final RestClient http;
    private final TokenProvider tokens;
    private final String spreadsheetId;
    private final int sheetId;

    public SheetsClient(RestClient http, TokenProvider tokens, String spreadsheetId, int sheetId) {
        if (spreadsheetId == null || !spreadsheetId.matches("[a-zA-Z0-9_-]+") || sheetId < 0) {
            throw new IllegalArgumentException("Configuracao de planilha invalida.");
        }
        this.http = http;
        this.tokens = tokens;
        this.spreadsheetId = spreadsheetId;
        this.sheetId = sheetId;
    }

    public record Schema(String title, List<String> headers) { }

    public Schema inspect() {
        String title = title();
        List<List<String>> rows = read(title, true);
        return new Schema(title, rows.isEmpty() ? List.of() : rows.getFirst());
    }

    private String title() {
        try {
            String token = tokens.token();
            JsonNode metadata = http.get().uri(builder -> builder.pathSegment(spreadsheetId)
                    .queryParam("fields", "sheets(properties(sheetId,title))").build())
                    .headers(h -> h.setBearerAuth(token)).retrieve().body(JsonNode.class);
            if (metadata != null) {
                for (JsonNode sheet : metadata.path("sheets")) {
                    JsonNode p = sheet.path("properties");
                    if (p.path("sheetId").asInt(-1) == sheetId) {
                        return p.path("title").asText();
                    }
                }
            }
            throw new SheetsAccessException();
        } catch (Exception ex) {
            throw new SheetsAccessException();
        }
    }

    public List<List<String>> readRows() { return read(title(), false); }

    private List<List<String>> read(String title, boolean headersOnly) {
        try {
            String range = "'" + title.replace("'", "''") + "'" + (headersOnly ? "!1:1" : "");
            String token = tokens.token();
            JsonNode response = http.get().uri(builder -> builder.pathSegment(spreadsheetId, "values", range)
                    .queryParam("majorDimension", "ROWS").queryParam("valueRenderOption", "FORMATTED_VALUE").build())
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve().body(JsonNode.class);
            if (response == null || (!response.has("range") && !response.has("values"))) throw new SheetsAccessException();
            List<List<String>> rows = new ArrayList<>();
            JsonNode values = response.path("values");
            for (JsonNode row : values) {
                List<String> cells = new ArrayList<>();
                for (JsonNode cell : row) cells.add(cell.asText());
                rows.add(List.copyOf(cells));
            }
            return List.copyOf(rows);
        } catch (Exception ex) {
            throw new SheetsAccessException();
        }
    }
}
