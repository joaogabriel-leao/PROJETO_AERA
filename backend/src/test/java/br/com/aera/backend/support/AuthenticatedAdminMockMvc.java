package br.com.aera.backend.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Para testes de regra de negocio dos modulos: toda requisicao do MockMvc
 * sai como um ADMIN autenticado e com token CSRF valido. As regras de acesso
 * em si sao testadas em {@code SecurityRulesTest} e {@code AuthFlowTest}.
 */
@TestConfiguration
public class AuthenticatedAdminMockMvc {

    @Bean
    MockMvcBuilderCustomizer authenticatedAdminByDefault() {
        return builder -> builder.defaultRequest(get("/").with(user("admin@teste").roles("ADMIN")).with(csrf()));
    }
}
