package br.com.aera.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.aera.backend.auth.domain.AppUser;
import br.com.aera.backend.auth.domain.UserRole;
import br.com.aera.backend.auth.repository.AppUserRepository;
import br.com.aera.backend.auth.service.LoginAttemptService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Fluxo real de autenticacao: usuarios no banco, senha com BCrypt, sessao
 * HTTP e token CSRF, sem usuarios "fake" do Spring Security Test.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowTest {

    private static final String ADMIN_EMAIL = "admin.teste@aera.local";
    private static final String ADMIN_PASSWORD = "frase secreta do admin de teste";
    private static final String SEC_EMAIL = "secretaria.teste@aera.local";
    private static final String SEC_PASSWORD = "frase secreta da secretaria";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private AppUserRepository repository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private LoginAttemptService loginAttempts;

    @BeforeEach
    void criarUsuarios() {
        limpar();
        salvar("Admin Teste", ADMIN_EMAIL, ADMIN_PASSWORD, UserRole.ADMIN);
        salvar("Secretaria Teste", SEC_EMAIL, SEC_PASSWORD, UserRole.SECRETARIA);
    }

    @AfterEach
    void limpar() {
        repository.findAll().stream().filter(u -> u.getEmail().endsWith(".teste@aera.local")
                || u.getEmail().endsWith("@teste.aera.local")).forEach(repository::delete);
        loginAttempts.reset();
    }

    @Test
    void loginCriaSessaoTrocaIdEPermiteAcessoAteLogout() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String csrf = csrfToken(session);
        String idAntes = session.getId();

        mockMvc.perform(post("/api/auth/login").contextPath("/api").session(session).header("X-XSRF-TOKEN", csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "  ADMIN.Teste@aera.local ", "password", ADMIN_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(content().string(not(containsString("password"))));

        assertThat(session.getId()).as("session fixation: ID deve mudar no login").isNotEqualTo(idAntes);

        mockMvc.perform(get("/api/auth/me").contextPath("/api").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Admin Teste"));

        // O token CSRF anterior ao login nao vale mais.
        mockMvc.perform(withCsrf(post("/api/auth/logout"), session, csrf))
                .andExpect(status().isForbidden());

        mockMvc.perform(withCsrf(post("/api/auth/logout"), session, csrfToken(session)))
                .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();

        mockMvc.perform(get("/api/auth/me").contextPath("/api"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void credenciaisInvalidasTemMensagemGenerica() throws Exception {
        String senhaErrada = login(ADMIN_EMAIL, "senha errada qualquer", new MockHttpSession())
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String emailInexistente = login("ninguem@teste.aera.local", "senha errada qualquer", new MockHttpSession())
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertThat(mapper.readTree(senhaErrada).get("message").asText())
                .isEqualTo(mapper.readTree(emailInexistente).get("message").asText())
                .isEqualTo("E-mail ou senha invalidos.");
    }

    @Test
    void usuarioInativoNaoConsegueLogar() throws Exception {
        AppUser user = repository.findByEmail(SEC_EMAIL).orElseThrow();
        user.setActive(false);
        repository.save(user);

        login(SEC_EMAIL, SEC_PASSWORD, new MockHttpSession())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-mail ou senha invalidos."));
    }

    @Test
    void loginSemTokenCsrfERejeitado() throws Exception {
        mockMvc.perform(post("/api/auth/login").contextPath("/api").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASSWORD))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("CSRF_TOKEN_INVALID"));
    }

    @Test
    void bloqueiaTemporariamenteAposTentativasErradas() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(SEC_EMAIL, "tentativa errada " + i, new MockHttpSession()).andExpect(status().isUnauthorized());
        }
        // Mesmo com a senha correta, o e-mail fica bloqueado por um tempo.
        login(SEC_EMAIL, SEC_PASSWORD, new MockHttpSession())
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void desativarUsuarioDerrubaSessaoAberta() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        MockHttpSession secretaria = logado(SEC_EMAIL, SEC_PASSWORD);
        mockMvc.perform(get("/api/alunos").contextPath("/api").session(secretaria)).andExpect(status().isOk());

        String id = repository.findByEmail(SEC_EMAIL).orElseThrow().getId().toString();
        mockMvc.perform(withCsrf(patch("/api/usuarios/" + id), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/alunos").contextPath("/api").session(secretaria))
                .andExpect(status().isUnauthorized());
        assertThat(secretaria.isInvalid()).isTrue();
    }

    @Test
    void trocaDePerfilValeImediatamente() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        MockHttpSession secretaria = logado(SEC_EMAIL, SEC_PASSWORD);
        String id = repository.findByEmail(SEC_EMAIL).orElseThrow().getId().toString();

        mockMvc.perform(withCsrf(patch("/api/usuarios/" + id), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk());

        // A sessao antiga (com perfil SECRETARIA) e derrubada.
        mockMvc.perform(get("/api/patrimonio").contextPath("/api").session(secretaria))
                .andExpect(status().isUnauthorized());
        // Ao logar de novo, ja vale o perfil ADMIN (acesso a /usuarios).
        MockHttpSession novaSessao = logado(SEC_EMAIL, SEC_PASSWORD);
        mockMvc.perform(get("/api/usuarios").contextPath("/api").session(novaSessao))
                .andExpect(status().isOk());
    }

    @Test
    void novoUsuarioPrecisaTrocarSenhaTemporariaAntesDeUsarOSistema() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        mockMvc.perform(withCsrf(post("/api/usuarios"), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Novo Membro", "email", "novo@teste.aera.local",
                                "role", "SECRETARIA", "temporaryPassword", "senha temporaria inicial"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        MockHttpSession novo = logado("novo@teste.aera.local", "senha temporaria inicial");
        mockMvc.perform(get("/api/alunos").contextPath("/api").session(novo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("PASSWORD_CHANGE_REQUIRED"));

        mockMvc.perform(withCsrf(patch("/api/auth/senha"), novo, csrfToken(novo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "senha temporaria inicial",
                                "newPassword", "minha nova frase secreta"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));

        // A propria sessao continua valida apos a troca.
        mockMvc.perform(get("/api/alunos").contextPath("/api").session(novo)).andExpect(status().isOk());
    }

    @Test
    void trocaDeSenhaExigeSenhaAtualEPoliticaMinima() throws Exception {
        MockHttpSession session = logado(SEC_EMAIL, SEC_PASSWORD);
        mockMvc.perform(withCsrf(patch("/api/auth/senha"), session, csrfToken(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "senha atual errada", "newPassword", "outra frase longa ok"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Senha atual incorreta."));

        mockMvc.perform(withCsrf(patch("/api/auth/senha"), session, csrfToken(session))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", SEC_PASSWORD, "newPassword", "curta"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("pelo menos 12")));
    }

    @Test
    void adminNaoPodeRemoverOProprioAcesso() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        String id = repository.findByEmail(ADMIN_EMAIL).orElseThrow().getId().toString();
        mockMvc.perform(withCsrf(patch("/api/usuarios/" + id), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void editarEmailDerrubaSessaoEPermiteLoginComONovoEmail() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        MockHttpSession secretaria = logado(SEC_EMAIL, SEC_PASSWORD);
        String id = repository.findByEmail(SEC_EMAIL).orElseThrow().getId().toString();

        mockMvc.perform(withCsrf(patch("/api/usuarios/" + id), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "Nova.Secretaria@AERA.local"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("nova.secretaria@aera.local"));

        mockMvc.perform(get("/api/alunos").contextPath("/api").session(secretaria))
                .andExpect(status().isUnauthorized());
        assertThat(repository.findByEmail("nova.secretaria@aera.local")).isPresent();
        logado("nova.secretaria@aera.local", SEC_PASSWORD);
    }

    @Test
    void editarEmailParaOJaUsadoRetorna409() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        String id = repository.findByEmail(SEC_EMAIL).orElseThrow().getId().toString();
        mockMvc.perform(withCsrf(patch("/api/usuarios/" + id), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", ADMIN_EMAIL.toUpperCase()))))
                .andExpect(status().isConflict());
    }

    @Test
    void editarEmailInvalidoOuVazioRetorna400() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        String id = repository.findByEmail(SEC_EMAIL).orElseThrow().getId().toString();
        for (String email : new String[] {"nao-e-email", "   "}) {
            mockMvc.perform(withCsrf(patch("/api/usuarios/" + id), admin, csrfToken(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("email", email))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void emailDuplicadoRetorna409() throws Exception {
        MockHttpSession admin = logado(ADMIN_EMAIL, ADMIN_PASSWORD);
        mockMvc.perform(withCsrf(post("/api/usuarios"), admin, csrfToken(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Outra", "email", SEC_EMAIL.toUpperCase(),
                                "role", "SECRETARIA", "temporaryPassword", "senha temporaria inicial"))))
                .andExpect(status().isConflict());
    }

    // ---------------------------------------------------------------- helpers

    private void salvar(String name, String email, String password, UserRole role) {
        AppUser user = new AppUser();
        user.setName(name);
        user.setEmail(email);
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode(password));
        repository.save(user);
    }

    private String csrfToken(MockHttpSession session) throws Exception {
        String body = mockMvc.perform(get("/api/auth/csrf").contextPath("/api").session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode node = mapper.readTree(body);
        assertThat(node.get("headerName").asText()).isEqualTo("X-XSRF-TOKEN");
        return node.get("token").asText();
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password,
                                                                    MockHttpSession session) throws Exception {
        return mockMvc.perform(withCsrf(post("/api/auth/login"), session, csrfToken(session))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("email", email, "password", password))));
    }

    private MockHttpSession logado(String email, String password) throws Exception {
        MockHttpSession session = new MockHttpSession();
        login(email, password, session).andExpect(status().isOk());
        return session;
    }

    private static MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder builder,
                                                          MockHttpSession session, String token) {
        return builder.contextPath("/api").session(session).header("X-XSRF-TOKEN", token);
    }

    private String json(Object value) throws Exception {
        return mapper.writeValueAsString(value);
    }
}
