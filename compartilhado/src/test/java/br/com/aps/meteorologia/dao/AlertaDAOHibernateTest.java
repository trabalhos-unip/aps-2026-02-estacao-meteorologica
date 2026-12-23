package br.com.aps.meteorologia.dao;

import br.com.aps.meteorologia.config.HibernateUtil;
import br.com.aps.meteorologia.dao.impl.AlertaDAOHibernate;
import br.com.aps.meteorologia.dao.impl.EstacaoDAOHibernate;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.InscricaoAlerta;
import br.com.aps.meteorologia.model.TipoAlerta;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Testa inscrições e controle de repetição no DAO real, com H2 em memória no lugar do MySQL. */
class AlertaDAOHibernateTest {

    private static final Instant AGORA = Instant.parse("2026-12-23T18:00:00Z");
    private static final IAlertaDAO.Limites FOLGADO = new IAlertaDAO.Limites(100, 50);
    private static final Map<String, String> BANCO_DE_TESTE = Map.of(
            "hibernate.connection.driver_class", "org.h2.Driver",
            "hibernate.connection.url", "jdbc:h2:mem:alertas;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "hibernate.connection.username", "sa",
            "hibernate.connection.password", "",
            "hibernate.hbm2ddl.auto", "create-drop");

    private final IAlertaDAO dao = new AlertaDAOHibernate();
    private final IEstacaoDAO estacoes = new EstacaoDAOHibernate();
    private Estacao sorocaba;
    private Estacao fortaleza;

    @BeforeAll
    static void usarBancoDeTeste() {
        HibernateUtil.fechar();
        BANCO_DE_TESTE.forEach(System::setProperty);
    }

    @AfterAll
    static void encerrar() {
        HibernateUtil.fechar();
        BANCO_DE_TESTE.keySet().forEach(System::clearProperty);
    }

    @BeforeEach
    void preparar() {
        HibernateUtil.getSessionFactory().inTransaction(sessao -> {
            sessao.createMutationQuery("delete from InscricaoAlerta").executeUpdate();
            sessao.createMutationQuery("delete from AlertaEnviado").executeUpdate();
        });
        sorocaba = estacoes.salvarEAtivar("Sorocaba", "SP", -23.5, -47.45, null);
        fortaleza = estacoes.salvarEAtivar("Fortaleza", "CE", -3.7, -38.5, null);
    }

    private static InscricaoAlerta inscricao(Estacao estacao, String aparelho, TipoAlerta... tipos) {
        InscricaoAlerta inscricao = new InscricaoAlerta();
        inscricao.setEstacaoId(estacao.getId());
        inscricao.setEndpoint("https://fcm.googleapis.com/fcm/send/" + aparelho);
        inscricao.setChaveP256dh("chave");
        inscricao.setChaveAuth("segredo");
        inscricao.setTipos(Set.of(tipos));
        inscricao.setAtualizadaEm(AGORA);
        return inscricao;
    }

    @Test
    void oMesmoAparelhoTemUmaInscricaoSoEAcompanhaACidade() {
        dao.salvarInscricao(inscricao(sorocaba, "a", TipoAlerta.TEMPESTADE), FOLGADO);
        dao.salvarInscricao(inscricao(fortaleza, "a", TipoAlerta.AR_SECO, TipoAlerta.CHUVA_FORTE), FOLGADO);

        assertThat(dao.buscarInscricoes(sorocaba.getId())).isEmpty();
        assertThat(dao.buscarInscricoes(fortaleza.getId())).singleElement()
                .satisfies(salva -> assertThat(salva.getTipos()).containsExactlyInAnyOrder(TipoAlerta.CHUVA_FORTE, TipoAlerta.AR_SECO));
        assertThat(dao.buscarEstacoesComInscricao()).extracting(Estacao::getCidade).containsExactly("Fortaleza");
    }

    @Test
    void desligarApagaAInscricaoERepetirNaoFalha() {
        InscricaoAlerta salva = inscricao(sorocaba, "a", TipoAlerta.TEMPESTADE);
        dao.salvarInscricao(salva, FOLGADO);
        dao.removerInscricao(salva.getEndpoint());
        dao.removerInscricao(salva.getEndpoint());
        assertThat(dao.buscarEstacoesComInscricao()).isEmpty();
    }

    @Test
    void recusaCidadeOuAparelhoAcimaDoLimiteMasDeixaAtualizarQuemJaEstaInscrito() {
        IAlertaDAO.Limites umaCidadeDoisAparelhos = new IAlertaDAO.Limites(2, 1);
        assertThat(dao.salvarInscricao(inscricao(sorocaba, "a", TipoAlerta.TEMPESTADE), umaCidadeDoisAparelhos)).isTrue();
        assertThat(dao.salvarInscricao(inscricao(fortaleza, "b", TipoAlerta.TEMPESTADE), umaCidadeDoisAparelhos)).isFalse();
        assertThat(dao.salvarInscricao(inscricao(sorocaba, "b", TipoAlerta.TEMPESTADE), umaCidadeDoisAparelhos)).isTrue();
        assertThat(dao.salvarInscricao(inscricao(sorocaba, "c", TipoAlerta.TEMPESTADE), umaCidadeDoisAparelhos)).isFalse();
        assertThat(dao.salvarInscricao(inscricao(sorocaba, "a", TipoAlerta.AR_SECO), umaCidadeDoisAparelhos)).isTrue();
    }

    @Test
    void oMesmoAlertaSoSaiDeNovoDepoisDoPrazo() {
        Duration prazo = Duration.ofHours(6);
        assertThat(reservar(sorocaba, TipoAlerta.CHUVA_FORTE, AGORA, prazo)).isTrue();
        assertThat(reservar(sorocaba, TipoAlerta.CHUVA_FORTE, AGORA.plus(prazo).minusSeconds(1), prazo)).isFalse();
        assertThat(reservar(sorocaba, TipoAlerta.TEMPESTADE, AGORA, prazo)).isTrue();
        assertThat(reservar(fortaleza, TipoAlerta.CHUVA_FORTE, AGORA, prazo)).isTrue();
        assertThat(reservar(sorocaba, TipoAlerta.CHUVA_FORTE, AGORA.plus(prazo), prazo)).isTrue();
        assertThat(reservar(sorocaba, TipoAlerta.CHUVA_FORTE, AGORA.plus(prazo).plusSeconds(1), prazo)).isFalse();
    }

    @Test
    void testePendenteSaiUmaVezSoParaOAparelhoQuePediu() {
        InscricaoAlerta pediu = inscricao(sorocaba, "a", TipoAlerta.TEMPESTADE);
        dao.salvarInscricao(pediu, FOLGADO);
        dao.salvarInscricao(inscricao(sorocaba, "b", TipoAlerta.TEMPESTADE), FOLGADO);

        assertThat(dao.pedirTeste("https://fcm.googleapis.com/fcm/send/desconhecido", AGORA)).isFalse();
        assertThat(dao.pedirTeste(pediu.getEndpoint(), AGORA)).isTrue();
        assertThat(dao.retirarTestesPendentes(AGORA)).extracting(InscricaoAlerta::getEndpoint).containsExactly(pediu.getEndpoint());
        assertThat(dao.retirarTestesPendentes(AGORA)).isEmpty();
    }

    @Test
    void testeAntigoEDescartadoSemEnviar() {
        InscricaoAlerta pediu = inscricao(sorocaba, "a", TipoAlerta.TEMPESTADE);
        dao.salvarInscricao(pediu, FOLGADO);
        dao.pedirTeste(pediu.getEndpoint(), AGORA);
        assertThat(dao.retirarTestesPendentes(AGORA.plusSeconds(1))).isEmpty();
        assertThat(dao.retirarTestesPendentes(AGORA)).isEmpty();
    }

    private boolean reservar(Estacao estacao, TipoAlerta tipo, Instant quando, Duration prazo) {
        return dao.reservarEnvio(estacao.getId(), tipo, quando, quando.minus(prazo));
    }
}
