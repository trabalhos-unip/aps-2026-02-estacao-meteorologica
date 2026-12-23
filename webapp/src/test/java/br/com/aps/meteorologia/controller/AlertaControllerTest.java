package br.com.aps.meteorologia.controller;

import br.com.aps.meteorologia.alerta.InscricaoAlertaService;
import br.com.aps.meteorologia.alerta.LimitePorVisitante;
import br.com.aps.meteorologia.dao.IAlertaDAO;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.TipoAlerta;
import br.com.aps.meteorologia.service.EstacaoNaoEncontradaException;
import br.com.aps.meteorologia.service.EstacoesEmUsoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Base64;
import java.util.Optional;
import java.util.Set;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrato HTTP dos alertas, do pedido até o que chega ao DAO. */
class AlertaControllerTest {

    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/aparelho";
    private static final String P256DH = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[65]);
    private static final String AUTH = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]);

    private final IAlertaDAO dao = mock(IAlertaDAO.class);
    private final EstacoesEmUsoService estacoes = mock(EstacoesEmUsoService.class);
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        Estacao sorocaba = mock(Estacao.class);
        when(sorocaba.getId()).thenReturn(7L);
        when(estacoes.localizar("Sorocaba", "SP")).thenReturn(Optional.of(sorocaba));
        when(dao.salvarInscricao(any(), any())).thenReturn(true);
        mvc = montar("chave-publica", 100);
    }

    private MockMvc montar(String chavePublica, int porMinuto) {
        return MockMvcBuilders.standaloneSetup(new AlertaController(
                new InscricaoAlertaService(dao, estacoes, chavePublica, 100, 50), new LimitePorVisitante(porMinuto))).build();
    }

    private static String corpo(String endpoint, String p256dh, String auth, String cidade, String tipos) {
        return """
                {"endpoint":"%s","p256dh":"%s","auth":"%s","cidade":"%s","estado":"SP","tipos":%s}""".formatted(endpoint, p256dh, auth, cidade, tipos);
    }

    private ResultActions inscrever(String corpo) throws Exception {
        return mvc.perform(put("/api/v1/alertas/inscricao").contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void inscreveNaCidadeENosTiposPedidos() throws Exception {
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[\"TEMPESTADE\",\"AR_SECO\"]")).andExpect(status().isNoContent());
        verify(dao).salvarInscricao(argThat(inscricao -> inscricao.getEstacaoId() == 7L && inscricao.getEndpoint().equals(ENDPOINT)
                && inscricao.getTipos().equals(Set.of(TipoAlerta.TEMPESTADE, TipoAlerta.AR_SECO))), any());
        verify(estacoes, never()).abrir(any(), any()); // inscrição não coloca a cidade na coleta completa
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://fcm.googleapis.com/x", "https://exemplo.com/x", "https://127.0.0.1/x", "https://mysql:3306/",
            "https://fcm.googleapis.com:8080/x", "https://fcm.googleapis.com@exemplo.com/x", "https://a@fcm.googleapis.com/x",
            "https://exemplo.com/?fcm.googleapis.com", "https://falsopush.apple.com/x", "https://push.apple.com.exemplo.com/x", "nada", ""})
    void recusaEnderecoQueNaoEDeUmServicoDeNotificacao(String endpoint) throws Exception {
        inscrever(corpo(endpoint, P256DH, AUTH, "Sorocaba", "[\"TEMPESTADE\"]")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").isNotEmpty());
        verifyNoInteractions(dao);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://web.push.apple.com/x", "https://updates.push.services.mozilla.com/wpush/v2/x", "https://wns2-bl2p.notify.windows.com/w/?token=x"})
    void aceitaOsOutrosNavegadores(String endpoint) throws Exception {
        inscrever(corpo(endpoint, P256DH, AUTH, "Sorocaba", "[\"TEMPESTADE\"]")).andExpect(status().isNoContent());
    }

    @Test
    void recusaChavesETiposInvalidos() throws Exception {
        inscrever(corpo(ENDPOINT, AUTH, AUTH, "Sorocaba", "[\"TEMPESTADE\"]")).andExpect(status().isBadRequest());
        inscrever(corpo(ENDPOINT, P256DH, "***", "Sorocaba", "[\"TEMPESTADE\"]")).andExpect(status().isBadRequest());
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[]")).andExpect(status().isBadRequest());
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[null]")).andExpect(status().isBadRequest());
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[\"GRANIZO\"]")).andExpect(status().isBadRequest());
        inscrever("{quebrado").andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").value("Pedido inválido"));
        verifyNoInteractions(dao);
    }

    @Test
    void cidadeSemCadastroVira404EFaltaDeVagaVira503() throws Exception {
        when(estacoes.localizar("Nenhures", "SP")).thenThrow(new EstacaoNaoEncontradaException("Esta cidade ainda não foi cadastrada"));
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Nenhures", "[\"TEMPESTADE\"]")).andExpect(status().isNotFound());
        when(dao.salvarInscricao(any(), any())).thenReturn(false);
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[\"TEMPESTADE\"]")).andExpect(status().isServiceUnavailable());
    }

    @Test
    void cancelaPeloEndereco() throws Exception {
        mvc.perform(delete("/api/v1/alertas/inscricao").contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\":\"" + ENDPOINT + "\"}"))
                .andExpect(status().isNoContent());
        verify(dao).removerInscricao(ENDPOINT);
    }

    @Test
    void avisoDeTesteSoParaAparelhoInscrito() throws Exception {
        var pedido = post("/api/v1/alertas/teste").contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\":\"" + ENDPOINT + "\"}");
        mvc.perform(pedido).andExpect(status().isNotFound()).andExpect(jsonPath("$.erro").isNotEmpty());
        when(dao.pedirTeste(eq(ENDPOINT), any())).thenReturn(true);
        mvc.perform(pedido).andExpect(status().isAccepted());
        mvc.perform(post("/api/v1/alertas/teste").contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\":\"https://exemplo.com/x\"}"))
                .andExpect(status().isBadRequest());
        mvc = montar("", 100);
        mvc.perform(pedido).andExpect(status().isServiceUnavailable());
    }

    @Test
    void semChaveOSiteSabeQueNaoHaAlertas() throws Exception {
        mvc.perform(get("/api/v1/alertas/configuracao")).andExpect(jsonPath("$.chavePublica").value("chave-publica"));
        mvc = montar("", 100);
        mvc.perform(get("/api/v1/alertas/configuracao")).andExpect(status().isOk()).andExpect(jsonPath("$.chavePublica").value(nullValue()));
        inscrever(corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[\"TEMPESTADE\"]")).andExpect(status().isServiceUnavailable());
    }

    @Test
    void limitaPedidosPorVisitanteSemPrejudicarOsOutros() throws Exception {
        mvc = montar("chave-publica", 1);
        String corpo = corpo(ENDPOINT, P256DH, AUTH, "Sorocaba", "[\"TEMPESTADE\"]");
        var pedido = put("/api/v1/alertas/inscricao").contentType(MediaType.APPLICATION_JSON).content(corpo).header("X-Forwarded-For", "203.0.113.1");
        mvc.perform(pedido).andExpect(status().isNoContent());
        mvc.perform(pedido).andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
        inscrever(corpo).andExpect(status().isNoContent());
    }
}
