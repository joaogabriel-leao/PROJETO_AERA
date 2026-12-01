package br.com.aera.backend.instituicao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import br.com.aera.backend.auth.repository.AppUserRepository;
import br.com.aera.backend.auth.security.AppUserDetails;
import br.com.aera.backend.instituicao.repository.InstituicaoRepository;
import br.com.aera.backend.support.AuthenticatedAdminMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Testes de integracao de /api/instituicao (MockMvc + H2 em memoria).
 *
 * <p>Os requests usam um ADMIN real do banco como principal, porque o
 * servico grava o id de quem alterou (auditoria).</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthenticatedAdminMockMvc.class)
class InstituicaoControllerTest {

    private static final String PAYLOAD_VALIDO = """
            {
              "name": "AERA Escolinha",
              "cnpj": "12.345.678/0001-90",
              "phone": "(11) 91234-5678",
              "email": "contato@aera.org.br",
              "address": "Rua das Flores, 100 - Centro"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InstituicaoRepository repository;

    @Autowired
    private AppUserRepository userRepository;

    @BeforeEach
    void limparBase() {
        repository.deleteAll();
    }

    private RequestPostProcessor adminAutenticado() {
        AppUser admin = userRepository.findByEmail("admin.instituicao@teste.aera.local").orElseGet(() -> {
            AppUser novo = new AppUser();
            novo.setName("Admin Teste");
            novo.setEmail("admin.instituicao@teste.aera.local");
            novo.setPasswordHash("nao-usado");
            novo.setRole(UserRole.ADMIN);
            novo.setMustChangePassword(false);
            return userRepository.save(novo);
        });
        AppUserDetails principal = AppUserDetails.forAuthentication(admin);
        return authentication(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private MockHttpServletRequestBuilder salvar(String body) {
        return put("/api/instituicao").contextPath("/api")
                .contentType(MediaType.APPLICATION_JSON).content(body)
                .with(adminAutenticado()).with(csrf());
    }

    @Test
    void semCadastroRetornaCamposVazios() throws Exception {
        mockMvc.perform(get("/api/instituicao").contextPath("/api").with(adminAutenticado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").doesNotExist())
                .andExpect(jsonPath("$.cnpj").doesNotExist());
    }

    @Test
    void salvaEDevolveOsDadosDaInstituicao() throws Exception {
        mockMvc.perform(salvar(PAYLOAD_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AERA Escolinha"))
                .andExpect(jsonPath("$.cnpj").value("12345678000190"));

        mockMvc.perform(get("/api/instituicao").contextPath("/api").with(adminAutenticado()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AERA Escolinha"))
                .andExpect(jsonPath("$.cnpj").value("12345678000190"))
                .andExpect(jsonPath("$.phone").value("(11) 91234-5678"))
                .andExpect(jsonPath("$.email").value("contato@aera.org.br"))
                .andExpect(jsonPath("$.address").value("Rua das Flores, 100 - Centro"));
    }

    @Test
    void segundaGravacaoAtualizaOMesmoRegistro() throws Exception {
        mockMvc.perform(salvar(PAYLOAD_VALIDO)).andExpect(status().isOk());
        mockMvc.perform(salvar("{\"name\": \"AERA Nova\", \"cnpj\": \"\", \"phone\": \"  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AERA Nova"))
                .andExpect(jsonPath("$.cnpj").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist());

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void recusaNomeVazio() throws Exception {
        mockMvc.perform(salvar("{\"name\": \"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recusaCnpjComQuantidadeErradaDeDigitos() throws Exception {
        mockMvc.perform(salvar("{\"name\": \"AERA\", \"cnpj\": \"1234567800019\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("O CNPJ deve ter 14 digitos."));
    }

    @Test
    void recusaEmailInvalido() throws Exception {
        mockMvc.perform(salvar("{\"name\": \"AERA\", \"email\": \"nao-e-email\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void secretariaNaoAcessa() throws Exception {
        mockMvc.perform(get("/api/instituicao").contextPath("/api")
                        .with(user("sec@teste").roles("SECRETARIA")).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
