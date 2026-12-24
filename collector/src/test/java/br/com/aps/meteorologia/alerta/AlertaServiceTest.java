package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.client.FonteMeteorologicaException;
import br.com.aps.meteorologia.dao.IAlertaDAO;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.InscricaoAlerta;
import br.com.aps.meteorologia.model.TipoAlerta;
import br.com.aps.meteorologia.model.TipoErroColeta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AlertaServiceTest {

    /** 14h20 em Sorocaba. */
    private static final Instant AGORA = Instant.parse("2026-12-23T17:20:00Z");
    private static final LocalDateTime DEZESSEIS = LocalDateTime.of(2026, 12, 23, 16, 0);

    private final FontePrevisaoAlerta fonte = mock(FontePrevisaoAlerta.class);
    private final EnvioAlerta envio = mock(EnvioAlerta.class);
    private final IAlertaDAO dao = mock(IAlertaDAO.class);
    private final Estacao sorocaba = new Estacao();
    private final AlertaService servico = new AlertaService(fonte, envio, dao, Duration.ofMinutes(30), Clock.fixed(AGORA, ZoneOffset.UTC));

    @BeforeEach
    void preparar() {
        sorocaba.setId(1L);
        sorocaba.setCidade("Sorocaba");
        when(envio.disponivel()).thenReturn(true);
        when(envio.enviar(any(), any(), anyBoolean())).thenReturn(EnvioAlerta.Resultado.ENTREGUE);
        when(dao.buscarEstacoesComInscricao()).thenReturn(List.of(sorocaba));
        when(dao.reservarEnvio(any(), any(), any(), any())).thenReturn(true);
        when(fonte.buscarPrevisaoAlerta(sorocaba)).thenReturn(List.of(new HoraPrevista(DEZESSEIS, 25.0, 95, 72.0, null, null, null)));
    }

    private static InscricaoAlerta aparelho(String endpoint, TipoAlerta... tipos) {
        InscricaoAlerta inscricao = new InscricaoAlerta();
        inscricao.setEndpoint(endpoint);
        inscricao.setTipos(Set.of(tipos));
        return inscricao;
    }

    @Test
    void cadaAparelhoRecebeUmAvisoSoComOsTiposQueEscolheu() {
        InscricaoAlerta todos = aparelho("a", TipoAlerta.TEMPESTADE, TipoAlerta.CHUVA_FORTE, TipoAlerta.VENTO_FORTE);
        InscricaoAlerta soVento = aparelho("b", TipoAlerta.VENTO_FORTE), soFrio = aparelho("c", TipoAlerta.FRIO_FORTE);
        when(dao.buscarInscricoes(1L)).thenReturn(List.of(todos, soVento, soFrio));

        servico.verificarPendente();

        verify(envio).enviar(eq(todos), argThat(aviso -> aviso.titulo().equals("Previsão de tempestade em Sorocaba") && aviso.imagem().equals("tempestade")
                && aviso.texto().contains("chuva") && aviso.texto().contains("rajadas")), eq(true));
        verify(envio).enviar(eq(soVento), argThat(aviso -> aviso.titulo().equals("Previsão de vento forte em Sorocaba")), eq(true));
        verify(envio, never()).enviar(eq(soFrio), any(), anyBoolean());
    }

    @Test
    void naoRepeteOQueJaFoiEnviadoENaoReservaOQueNinguemPediu() {
        when(dao.buscarInscricoes(1L)).thenReturn(List.of(aparelho("a", TipoAlerta.CHUVA_FORTE)));
        when(dao.reservarEnvio(any(), any(), any(), any())).thenReturn(false);

        servico.verificarPendente();

        verify(dao).reservarEnvio(1L, TipoAlerta.CHUVA_FORTE, AGORA, AGORA.minus(Duration.ofHours(6)));
        verify(dao, never()).reservarEnvio(any(), eq(TipoAlerta.TEMPESTADE), any(), any());
        verify(envio, never()).enviar(any(), any(), anyBoolean());
    }

    @Test
    void apagaAInscricaoVencidaEMantemAQueSoFalhou() {
        InscricaoAlerta vencida = aparelho("vencida", TipoAlerta.TEMPESTADE), falhou = aparelho("falhou", TipoAlerta.TEMPESTADE);
        when(dao.buscarInscricoes(1L)).thenReturn(List.of(vencida, falhou));
        when(envio.enviar(eq(vencida), any(), anyBoolean())).thenReturn(EnvioAlerta.Resultado.VENCIDA);
        when(envio.enviar(eq(falhou), any(), anyBoolean())).thenReturn(EnvioAlerta.Resultado.FALHOU);

        servico.verificarPendente();

        verify(dao).removerInscricao("vencida");
        verify(dao, never()).removerInscricao("falhou");
    }

    @Test
    void consultaCadaCidadeUmaVezPorIntervaloEFalhaDaApiNaoDerrubaOColetor() {
        when(dao.buscarInscricoes(1L)).thenReturn(List.of());
        servico.verificarPendente();
        servico.verificarPendente();
        verify(fonte, times(1)).buscarPrevisaoAlerta(sorocaba);

        Estacao outra = new Estacao();
        outra.setId(2L);
        when(dao.buscarEstacoesComInscricao()).thenReturn(List.of(outra));
        when(fonte.buscarPrevisaoAlerta(outra)).thenThrow(new FonteMeteorologicaException("fora do ar", TipoErroColeta.REDE));
        servico.verificarPendente();
        assertThat(outra.getId()).isEqualTo(2L);
    }

    @Test
    void avisoDeTesteVaiSoParaQuemPediuENaoContaComoAlerta() {
        InscricaoAlerta pediu = aparelho("a", TipoAlerta.AR_SECO), vencida = aparelho("vencida", TipoAlerta.TEMPESTADE);
        pediu.setEstacaoId(1L);
        vencida.setEstacaoId(1L);
        when(dao.retirarTestesPendentes(AGORA.minus(Duration.ofMinutes(5)))).thenReturn(List.of(vencida, pediu));
        when(envio.enviar(eq(vencida), any(), anyBoolean())).thenReturn(EnvioAlerta.Resultado.VENCIDA);

        servico.enviarTestes();

        verify(envio).enviar(eq(pediu), eq(new MensagemAlerta("Ar muito seco hoje em Sorocaba",
                "Umidade mínima de 18%, baixa a partir das 14h. Beba água e evite exercício na rua.", "teste", "ar-seco")), eq(true));
        verify(dao).removerInscricao("vencida");
        verify(dao, never()).reservarEnvio(any(), any(), any(), any());
        verifyNoInteractions(fonte);
    }

    @Test
    void semChavesNaoConsultaNada() {
        when(envio.disponivel()).thenReturn(false);
        servico.enviarTestes();
        servico.verificarPendente();
        verifyNoInteractions(fonte, dao);
    }
}
