package br.com.aera.backend.alunos.integration;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SheetsClientTest {
    final RestClient.Builder builder = RestClient.builder().baseUrl("https://sheets.googleapis.com/v4/spreadsheets");
    final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    final SheetsClient client = new SheetsClient(builder.build(), () -> "ficticio", "planilha-ficticia", 42);
    void metadata() {
        server.expect(request -> assertThat(request.getURI().getPath()).endsWith("/planilha-ficticia"))
                .andRespond(withSuccess("{\"sheets\":[{\"properties\":{\"sheetId\":42,\"title\":\"Respostas ficticias\"}}]}", MediaType.APPLICATION_JSON));
    }

    void valuesRequest(org.springframework.http.client.ClientHttpRequest request) {
        assertThat(request.getURI().getPath()).contains("/values/'Respostas ficticias'");
        assertThat(request.getURI().getQuery()).contains("valueRenderOption=FORMATTED_VALUE");
        assertThat(request.getMethod()).isEqualTo(HttpMethod.GET);
    }

    @Test
    void leSomenteAbaSolicitadaSemSdkSheets() {
        metadata();
        server.expect(this::valuesRequest).andExpect(header("Authorization", "Bearer ficticio"))
                .andRespond(withSuccess("{\"values\":[[\"Nome completo\"],[\"Pessoa Ficticia\"]]}", MediaType.APPLICATION_JSON));
        assertThat(client.readRows()).hasSize(2);
        server.verify();
    }

    @Test
    void inspecaoLeApenasMetadadosEPrimeiraLinha() {
        metadata();
        server.expect(this::valuesRequest).andExpect(request -> assertThat(request.getURI().getPath()).endsWith("!1:1"))
                .andRespond(withSuccess("{\"values\":[[\"Nome completo\"]]}", MediaType.APPLICATION_JSON));
        assertThat(client.inspect().headers()).containsExactly("Nome completo");
        server.verify();
    }

    @Test
    void errosHttpNaoExpoemCorpoEPermitemNovaTentativa() {
        metadata();
        server.expect(this::valuesRequest).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("conteudo sigiloso ficticio"));
        metadata();
        server.expect(this::valuesRequest).andRespond(withSuccess("{\"range\":\"ficticia\"}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(client::readRows).isInstanceOf(SheetsAccessException.class)
                .hasMessage("Falha ao acessar Google Sheets.").hasNoCause();
        assertThat(client.readRows()).isEmpty();
        server.verify();
    }

    @Test
    void falhaDeTokenNaoExpoeCredencial() {
        var failing = new SheetsClient(builder.build(), () -> { throw new Exception("token ficticio secreto"); }, "fake", 42);
        assertThatThrownBy(failing::readRows).isInstanceOf(SheetsAccessException.class).hasNoCause();
    }
}
