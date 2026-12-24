package br.com.aps.meteorologia.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;

class PaginaWebControllerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new PaginaWebController()).build();

    @Test
    void privacidadeTemEnderecoProprio() throws Exception {
        mvc.perform(get("/privacidade")).andExpect(forwardedUrl("/privacidade.html"));
    }

    @Test
    void ajustesContinuaAbrindoAAplicacao() throws Exception {
        mvc.perform(get("/configuracoes")).andExpect(forwardedUrl("/index.html"));
    }
}
