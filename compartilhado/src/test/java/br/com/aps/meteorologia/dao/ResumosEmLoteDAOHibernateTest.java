package br.com.aps.meteorologia.dao;

import br.com.aps.meteorologia.config.HibernateUtil;
import br.com.aps.meteorologia.dao.impl.ResumoDiarioMeteorologicoDAOHibernate;
import br.com.aps.meteorologia.dao.impl.ResumoHorarioMeteorologicoDAOHibernate;
import br.com.aps.meteorologia.model.ResumoDiarioMeteorologico;
import br.com.aps.meteorologia.model.ResumoHorarioMeteorologico;
import br.com.aps.meteorologia.model.TipoResumoDiario;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Testa a gravação em lote dos resumos no DAO real, com H2 em memória no lugar do MySQL. */
class ResumosEmLoteDAOHibernateTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final Map<String, String> BANCO_DE_TESTE = Map.of(
            "hibernate.connection.driver_class", "org.h2.Driver",
            "hibernate.connection.url", "jdbc:h2:mem:resumos;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "hibernate.connection.username", "sa",
            "hibernate.connection.password", "",
            "hibernate.hbm2ddl.auto", "create-drop");

    private final ResumoHorarioMeteorologicoDAO horarios = new ResumoHorarioMeteorologicoDAOHibernate();
    private final ResumoDiarioMeteorologicoDAO diarios = new ResumoDiarioMeteorologicoDAOHibernate();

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
    void limparTabelas() {
        HibernateUtil.getSessionFactory().inTransaction(sessao -> {
            sessao.createMutationQuery("delete from ResumoHorarioMeteorologico").executeUpdate();
            sessao.createMutationQuery("delete from ResumoDiarioMeteorologico").executeUpdate();
        });
    }

    private static ResumoHorarioMeteorologico hora(long estacaoId, int deslocamento, double temperatura) {
        ResumoHorarioMeteorologico resumo = new ResumoHorarioMeteorologico();
        resumo.setEstacaoId(estacaoId);
        resumo.setDataHora(BASE.plusHours(deslocamento));
        resumo.setTipo(TipoResumoDiario.HISTORICO);
        resumo.setTemperatura(temperatura);
        resumo.setFonteDados("teste");
        resumo.setAtualizadoEm(BASE);
        return resumo;
    }

    private static List<ResumoHorarioMeteorologico> horas(long estacaoId, int de, int ate, double temperatura) {
        return IntStream.range(de, ate).mapToObj(indice -> hora(estacaoId, indice, temperatura)).toList();
    }

    private List<ResumoHorarioMeteorologico> gravadas(long estacaoId) {
        return horarios.buscarHistorico(estacaoId, BASE, BASE.plusDays(60));
    }

    @Test
    void repetirOLoteAtualizaSemDuplicarEPreservaOQueFicouForaDele() {
        horarios.salvarOuAtualizarTodos(1L, horas(1, 0, 48, 20));
        horarios.salvarOuAtualizarTodos(1L, horas(1, 24, 72, 25));

        List<ResumoHorarioMeteorologico> gravadas = gravadas(1);
        assertThat(gravadas).hasSize(72);
        assertThat(gravadas.subList(0, 24)).allMatch(hora -> hora.getTemperatura() == 20);
        assertThat(gravadas.subList(24, 72)).allMatch(hora -> hora.getTemperatura() == 25);
    }

    @Test
    void loteDeUmaEstacaoNaoAlteraOutra() {
        horarios.salvarOuAtualizarTodos(1L, horas(1, 0, 24, 20));
        horarios.salvarOuAtualizarTodos(2L, horas(2, 0, 24, 30));

        assertThat(gravadas(1)).hasSize(24).allMatch(hora -> hora.getTemperatura() == 20);
        assertThat(gravadas(2)).hasSize(24).allMatch(hora -> hora.getTemperatura() == 30);
    }

    @Test
    void falhaNoMeioDoLoteNaoDeixaNadaGravado() {
        ResumoHorarioMeteorologico invalida = hora(1, 10, 20);
        invalida.setFonteDados(null); // coluna obrigatória: o banco recusa
        List<ResumoHorarioMeteorologico> lote = List.of(hora(1, 0, 20), hora(1, 1, 20), invalida);

        assertThatThrownBy(() -> horarios.salvarOuAtualizarTodos(1L, lote)).isInstanceOf(PersistenciaException.class);
        assertThat(gravadas(1)).isEmpty();
    }

    @Test
    void recusaResumoDeOutraEstacaoEAceitaLoteVazio() {
        List<ResumoHorarioMeteorologico> lote = horas(2, 0, 1, 20);
        assertThatThrownBy(() -> horarios.salvarOuAtualizarTodos(1L, lote)).isInstanceOf(IllegalArgumentException.class);
        horarios.salvarOuAtualizarTodos(1L, List.of());
        assertThat(gravadas(1)).isEmpty();
    }

    @Test
    void resumosDiariosTambemSaoAtualizadosSemDuplicar() {
        diarios.salvarOuAtualizarTodos(1L, List.of(dia(0, 20), dia(1, 20)));
        diarios.salvarOuAtualizarTodos(1L, List.of(dia(1, 25), dia(2, 25)));

        assertThat(diarios.buscarHistorico(1L, BASE.toLocalDate(), BASE.toLocalDate().plusDays(9)))
                .extracting(ResumoDiarioMeteorologico::getTemperaturaMedia).containsExactly(20.0, 25.0, 25.0);
    }

    private static ResumoDiarioMeteorologico dia(int deslocamento, double temperatura) {
        ResumoDiarioMeteorologico resumo = new ResumoDiarioMeteorologico();
        LocalDate data = BASE.toLocalDate().plusDays(deslocamento);
        resumo.setEstacaoId(1L);
        resumo.setData(data);
        resumo.setTipo(TipoResumoDiario.HISTORICO);
        resumo.setTemperaturaMedia(temperatura);
        resumo.setFonteDados("teste");
        resumo.setAtualizadoEm(BASE);
        return resumo;
    }
}
