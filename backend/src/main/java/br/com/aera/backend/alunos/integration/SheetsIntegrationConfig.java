package br.com.aera.backend.alunos.integration;

import com.google.auth.oauth2.ServiceAccountCredentials;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@Profile("dev & !prod")
@ConditionalOnProperty(name = "AERA_ALUNOS_SHEETS_ENABLED", havingValue = "true")
@EnableScheduling
public class SheetsIntegrationConfig {
    public static final String READONLY_SCOPE = "https://www.googleapis.com/auth/spreadsheets.readonly";

    /** Usado tambem pelo inspetor, que nunca le linhas de respostas. */
    public static SheetsClient client(String credentialsPath, String spreadsheetId, int sheetId) {
        try (InputStream input = Files.newInputStream(Path.of(credentialsPath))) {
            var credentials = ServiceAccountCredentials.fromStream(input).createScoped(List.of(READONLY_SCOPE));
            var transport = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build());
            transport.setReadTimeout(Duration.ofSeconds(30));
            var http = RestClient.builder().baseUrl("https://sheets.googleapis.com/v4/spreadsheets")
                    .requestFactory(transport).build();
            return new SheetsClient(http, () -> {
                credentials.refreshIfExpired();
                return credentials.getAccessToken().getTokenValue();
            }, spreadsheetId, sheetId);
        } catch (Exception ex) {
            throw new IllegalStateException("Nao foi possivel configurar a credencial externa do Google Sheets.");
        }
    }

    @Bean
    SheetsClient sheetsClient(
            @Value("${GOOGLE_APPLICATION_CREDENTIALS}") String credentials,
            @Value("${AERA_ALUNOS_SHEETS_SPREADSHEET_ID}") String spreadsheet,
            @Value("${AERA_ALUNOS_SHEETS_SHEET_ID}") int sheetId,
            @Value("${AERA_ALUNOS_SHEETS_INTERVAL_MS:60000}") long interval) {
        if (interval < 1000) throw new IllegalArgumentException("Intervalo minimo de sincronizacao: 1000 ms.");
        return client(credentials, spreadsheet, sheetId);
    }

    @Bean
    SheetsSynchronizer sheetsSynchronizer(SheetsClient client, StudentImportProcessor processor,
            @Value("${AERA_ALUNOS_SHEETS_SPREADSHEET_ID}") String spreadsheet,
            @Value("${AERA_ALUNOS_SHEETS_SHEET_ID}") int sheetId) {
        return new SheetsSynchronizer(client, processor, spreadsheet + ":" + sheetId);
    }
}
