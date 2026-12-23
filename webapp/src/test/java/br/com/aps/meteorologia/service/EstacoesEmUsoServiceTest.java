package br.com.aps.meteorologia.service;

import br.com.aps.meteorologia.dao.IEstacaoDAO;
import br.com.aps.meteorologia.dao.PersistenciaException;
import br.com.aps.meteorologia.model.Estacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Regras de cidade por visitante, com um cadastro em memória e um relógio controlado pelo teste. */
class EstacoesEmUsoServiceTest {

    private final CadastroEmMemoria cadastro = new CadastroEmMemoria();
    private final GeocodificacaoOpenMeteoService geocodificacao = mock(GeocodificacaoOpenMeteoService.class);
    private final RelogioDeTeste relogio = new RelogioDeTeste();
    private EstacoesEmUsoService servico;

    @BeforeEach
    void preparar() {
        for (String cidade : List.of("Campinas", "Recife", "Santos")) {
            when(geocodificacao.localizarBrasil(cidade, "SP"))
                    .thenReturn(new GeocodificacaoOpenMeteoService.Localizacao(cidade, "SP", -22, -47, "America/Sao_Paulo"));
        }
        cadastro.salvarEAtivar("Sorocaba", "SP", -23.5, -47.4, "America/Sao_Paulo");
        servico = new EstacoesEmUsoService(cadastro, geocodificacao, "Sorocaba", "SP", Duration.ofHours(2), 3, relogio);
    }

    @Test
    void trocarACidadeDeUmVisitanteNaoMudaADosOutros() {
        servico.selecionar("Campinas", "SP");
        servico.selecionar("Recife", "SP");

        assertThat(servico.abrir("Campinas", "SP").getCidade()).isEqualTo("Campinas");
        assertThat(servico.abrir("Recife", "SP").getCidade()).isEqualTo("Recife");
        assertThat(servico.abrir(null, null).getCidade()).isEqualTo("Sorocaba");
        assertThat(cadastro.emUso()).containsExactly("Sorocaba", "Campinas", "Recife");
    }

    @Test
    void cidadeAbandonadaSaiDaColetaEVoltaQuandoAlguemAbre() {
        servico.selecionar("Campinas", "SP");
        servico.selecionar("Recife", "SP");
        relogio.avancar(Duration.ofMinutes(90));
        servico.abrir("Recife", "SP");
        relogio.avancar(Duration.ofMinutes(31));
        servico.liberarSemUso();
        assertThat(cadastro.emUso()).containsExactly("Sorocaba", "Recife");

        servico.abrir("Campinas", "SP");
        assertThat(cadastro.emUso()).containsExactly("Sorocaba", "Campinas", "Recife");
    }

    @Test
    void acimaDoLimiteFicamAsAbertasPorUltimo() {
        for (String cidade : List.of("Campinas", "Recife", "Santos")) {
            servico.selecionar(cidade, "SP");
            relogio.avancar(Duration.ofMinutes(1));
        }
        servico.liberarSemUso();
        assertThat(cadastro.emUso()).containsExactly("Sorocaba", "Recife", "Santos");
    }

    @Test
    void depoisDeReiniciarACidadeEmUsoNaoSaiNaPrimeiraVerificacao() {
        cadastro.salvarEAtivar("Campinas", "SP", -22, -47, "America/Sao_Paulo");
        servico.liberarSemUso();
        assertThat(cadastro.emUso()).contains("Campinas");
        relogio.avancar(Duration.ofHours(3));
        servico.liberarSemUso();
        assertThat(cadastro.emUso()).containsExactly("Sorocaba");
    }

    @Test
    void cadastroSimultaneoDaMesmaCidadeUsaAQueEntrouPrimeiro() {
        cadastro.concorrente = true;
        assertThat(servico.selecionar("Campinas", "SP").getCidade()).isEqualTo("Campinas");
    }

    @Test
    void recusaPedidoIncompletoECidadeDesconhecida() {
        assertThatThrownBy(() -> servico.abrir("Campinas", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servico.selecionar(" ", "SP")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servico.abrir("Campinas", "SP")).isInstanceOf(EstacaoNaoEncontradaException.class);
    }

    private static final class RelogioDeTeste extends Clock {
        private Instant agora = Instant.parse("2026-12-23T12:00:00Z");
        void avancar(Duration tempo) { agora = agora.plus(tempo); }
        @Override public Instant instant() { return agora; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return this; }
    }

    private static final class CadastroEmMemoria implements IEstacaoDAO {
        private final List<Estacao> estacoes = new ArrayList<>();
        private boolean concorrente;

        List<String> emUso() { return buscarAtivas().stream().map(Estacao::getCidade).toList(); }

        @Override
        public Estacao salvarEAtivar(String cidade, String estado, double latitude, double longitude, String fusoHorario) {
            Estacao estacao = new Estacao();
            estacao.setId(estacoes.size() + 1L);
            estacao.setCidade(cidade);
            estacao.setEstado(estado);
            estacoes.add(estacao);
            if (concorrente) throw new PersistenciaException("Chave duplicada", null);
            return estacao;
        }

        @Override
        public Optional<Estacao> buscarPorCidadeEEstado(String cidade, String estado) {
            return estacoes.stream().filter(e -> e.getCidade().equalsIgnoreCase(cidade) && e.getEstado().equalsIgnoreCase(estado)).findFirst();
        }

        @Override
        public List<Estacao> buscarAtivas() { return estacoes.stream().filter(Estacao::isAtiva).toList(); }

        @Override
        public void definirAtiva(Long id, boolean ativa) {
            estacoes.stream().filter(e -> e.getId().equals(id)).forEach(e -> e.setAtiva(ativa));
        }
    }
}
