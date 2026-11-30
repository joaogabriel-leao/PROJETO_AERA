package br.com.aera.backend.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Matriz de acesso por perfil (ver SecurityConfig). */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityRulesTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @CsvSource({"/api/alunos", "/api/patrimonio", "/api/usuarios", "/api/auth/me", "/api/patrimonio/resumo"})
    void semLoginRetorna401EmJson(String path) throws Exception {
        mockMvc.perform(get(path).contextPath("/api").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").isString());
    }

    @ParameterizedTest(name = "{0} {1} {2} -> {3}")
    @CsvSource({
            "FINANCEIRO, GET,  /api/alunos,             200",
            "FINANCEIRO, POST, /api/alunos,             403",
            "FINANCEIRO, GET,  /api/patrimonio,         403",
            "FINANCEIRO, GET,  /api/usuarios,           403",
            "SECRETARIA, GET,  /api/alunos,             200",
            "SECRETARIA, GET,  /api/patrimonio,         200",
            "SECRETARIA, GET,  /api/financeiro/resumo,  403",
            "SECRETARIA, GET,  /api/usuarios,           403",
            "SECRETARIA, POST, /api/usuarios,           403",
            "ADMIN,      GET,  /api/usuarios,           200",
            "ADMIN,      GET,  /api/rota-inexistente,   403",
    })
    void respeitaMatrizDePerfis(String role, String method, String path, int expected) throws Exception {
        var request = "GET".equals(method) ? get(path) : post(path).contentType(MediaType.APPLICATION_JSON).content("{}");
        mockMvc.perform(request.contextPath("/api").with(user("u@teste").roles(role)).with(csrf()))
                .andExpect(status().is(expected));
    }

    @Test
    void escritaSemTokenCsrfRetorna403ComCodigoProprio() throws Exception {
        mockMvc.perform(post("/api/patrimonio").contextPath("/api").with(user("u@teste").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("CSRF_TOKEN_INVALID"));
    }

    @Test
    void respostasTrazemHeadersDeSeguranca() throws Exception {
        mockMvc.perform(get("/api/auth/csrf").contextPath("/api"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void corsLiberaSomenteOrigemConfiguradaComCredenciais() throws Exception {
        mockMvc.perform(options("/api/alunos").contextPath("/api")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

        mockMvc.perform(options("/api/alunos").contextPath("/api")
                        .header(HttpHeaders.ORIGIN, "https://site-malicioso.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }
}
