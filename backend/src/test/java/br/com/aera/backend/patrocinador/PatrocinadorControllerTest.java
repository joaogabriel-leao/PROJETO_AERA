package br.com.aera.backend.patrocinador;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.aera.backend.patrimonio.repository.AssetRepository;
import br.com.aera.backend.patrocinador.repository.PatrocinadorRepository;
import br.com.aera.backend.support.AuthenticatedAdminMockMvc;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Testes de integracao dos patrocinadores e do vinculo com itens de patrimonio.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthenticatedAdminMockMvc.class)
class PatrocinadorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private PatrocinadorRepository patrocinadorRepository;

    @BeforeEach
    void limparBase() {
        // Itens primeiro: eles referenciam patrocinadores.
        assetRepository.deleteAll();
        patrocinadorRepository.deleteAll();
    }

    @Test
    void deveCadastrarBuscarAtualizarEExcluirPatrocinador() throws Exception {
        MvcResult criado = mockMvc.perform(post("/patrocinadores")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Padaria Pao Quente", "contactName": "Maria", "phone": "11999990000" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Padaria Pao Quente")))
                .andExpect(jsonPath("$.cnpj").doesNotExist())
                .andReturn();
        String id = objectMapper.readTree(criado.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/patrocinadores/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactName", is("Maria")));

        mockMvc.perform(patch("/patrocinadores/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"phone\": \"11911112222\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone", is("11911112222")))
                .andExpect(jsonPath("$.name", is("Padaria Pao Quente")));

        mockMvc.perform(delete("/patrocinadores/{id}", id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/patrocinadores/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void resumoDeveContarOsPatrocinadores() throws Exception {
        mockMvc.perform(get("/patrocinadores/resumo"))
                .andExpect(jsonPath("$.total", is(0)));
        criarPatrocinador("Empresa Um");
        criarPatrocinador("Empresa Dois");
        mockMvc.perform(get("/patrocinadores/resumo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(2)));
    }

    @Test
    void deveExigirNomeDoPatrocinador() throws Exception {
        mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"phone\": \"11999990000\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Nome da empresa: campo obrigatório")));
    }

    @Test
    void deveGravarCnpjSomenteComDigitos() throws Exception {
        mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Empresa A\", \"cnpj\": \"12.345.678/0001-90\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cnpj", is("12345678000190")));
    }

    @Test
    void deveRejeitarCnpjComNumeroDeDigitosErrado() throws Exception {
        mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Empresa B\", \"cnpj\": \"123\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("14 dígitos")));
    }

    @Test
    void deveRejeitarCnpjJaCadastrado() throws Exception {
        mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Empresa C\", \"cnpj\": \"12345678000190\" }"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Outra\", \"cnpj\": \"12.345.678/0001-90\" }"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("CNPJ")));
    }

    @Test
    void deveListarEFiltrarPorNome() throws Exception {
        criarPatrocinador("Padaria Central");
        criarPatrocinador("Farmacia Saude");

        mockMvc.perform(get("/patrocinadores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[0].name", is("Farmacia Saude")));

        mockMvc.perform(get("/patrocinadores").param("search", "padaria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name", is("Padaria Central")));
    }

    @Test
    void deveVincularPatrocinadorAoItemEInformarONome() throws Exception {
        String sponsorId = criarPatrocinador("Mercado Bom Preco");

        MvcResult item = mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON)
                        .content(payloadItem("Bola doada", "\"" + sponsorId + "\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sponsorId", is(sponsorId)))
                .andExpect(jsonPath("$.sponsorName", is("Mercado Bom Preco")))
                .andReturn();
        String itemId = objectMapper.readTree(item.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/patrimonio/{id}", itemId))
                .andExpect(jsonPath("$.sponsorName", is("Mercado Bom Preco")));
    }

    @Test
    void itemSemPatrocinadorDeveFicarSemVinculo() throws Exception {
        mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON)
                        .content(payloadItem("Mesa comum", "\"\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sponsorId", nullValue()))
                .andExpect(jsonPath("$.sponsorName", nullValue()));
    }

    @Test
    void deveRejeitarPatrocinadorInexistenteNoItem() throws Exception {
        mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON)
                        .content(payloadItem("Item", "\"00000000-0000-0000-0000-000000000000\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("não existe mais")));
    }

    @Test
    void deveRemoverVinculoEnviandoPatrocinadorVazio() throws Exception {
        String sponsorId = criarPatrocinador("Loja Xyz");
        MvcResult item = mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON)
                        .content(payloadItem("Quadro", "\"" + sponsorId + "\"")))
                .andExpect(status().isCreated())
                .andReturn();
        String itemId = objectMapper.readTree(item.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/patrimonio/{id}", itemId).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"sponsorId\": \"\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sponsorId", nullValue()))
                .andExpect(jsonPath("$.sponsorName", nullValue()));
    }

    @Test
    void naoDeveExcluirPatrocinadorComItemVinculado() throws Exception {
        String sponsorId = criarPatrocinador("Empresa Doadora");
        MvcResult item = mockMvc.perform(post("/patrimonio").contentType(MediaType.APPLICATION_JSON)
                        .content(payloadItem("Cadeira doada", "\"" + sponsorId + "\"")))
                .andExpect(status().isCreated())
                .andReturn();
        String itemId = objectMapper.readTree(item.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(delete("/patrocinadores/{id}", sponsorId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("1 item(ns) de patrimônio vinculado(s)")));

        // Depois de desvincular, a exclusao funciona:
        mockMvc.perform(patch("/patrimonio/{id}", itemId).contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"sponsorId\": \"\" }"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/patrocinadores/{id}", sponsorId))
                .andExpect(status().isNoContent());
    }

    // ---- helpers ----

    private String criarPatrocinador(String nome) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/patrocinadores").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"" + nome + "\" }"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString()).get("id").asText();
    }

    private static String payloadItem(String nome, String sponsorIdJson) {
        return """
                { "name": "%s", "description": "Descricao do item", "category": "Movel", "quantity": 1,
                  "unit": "Unidade", "condition": "NOVO", "status": "DISPONIVEL", "acquisitionDate": "2024-01-10",
                  "sponsorId": %s }
                """.formatted(nome, sponsorIdJson);
    }
}
