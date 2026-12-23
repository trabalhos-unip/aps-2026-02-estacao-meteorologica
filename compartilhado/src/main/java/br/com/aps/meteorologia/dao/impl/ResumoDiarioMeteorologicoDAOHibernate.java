package br.com.aps.meteorologia.dao.impl;

import br.com.aps.meteorologia.dao.ResumoDiarioMeteorologicoDAO;
import br.com.aps.meteorologia.model.ResumoDiarioMeteorologico;
import br.com.aps.meteorologia.model.TipoResumoDiario;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Persistência idempotente dos resumos diários, sempre isolada por estação. */
public class ResumoDiarioMeteorologicoDAOHibernate implements ResumoDiarioMeteorologicoDAO {
    @Override
    public void salvarOuAtualizarTodos(Long estacaoId, List<ResumoDiarioMeteorologico> resumos) {
        resumos.forEach(resumo -> validar(estacaoId, resumo));
        if (resumos.isEmpty()) return;
        LocalDate inicio = resumos.stream().map(ResumoDiarioMeteorologico::getData).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate fim = resumos.stream().map(ResumoDiarioMeteorologico::getData).max(Comparator.naturalOrder()).orElseThrow();
        OperacaoHibernate.executarTransacao("Erro ao salvar os resumos diários", sessao -> {
            Map<Chave, ResumoDiarioMeteorologico> existentes = new HashMap<>();
            sessao.createQuery("from ResumoDiarioMeteorologico r where r.estacaoId = :estacaoId and r.data between :inicio and :fim",
                    ResumoDiarioMeteorologico.class).setParameter("estacaoId", estacaoId)
                    .setParameter("inicio", inicio).setParameter("fim", fim).getResultList()
                    .forEach(existente -> existentes.put(Chave.de(existente), existente));
            for (ResumoDiarioMeteorologico resumo : resumos) {
                ResumoDiarioMeteorologico existente = existentes.get(Chave.de(resumo));
                if (existente == null) sessao.persist(resumo); else copiar(resumo, existente);
            }
            return null;
        });
    }

    @Override
    public List<ResumoDiarioMeteorologico> buscarHistorico(Long estacaoId, LocalDate inicio, LocalDate fim) {
        return OperacaoHibernate.consultar("Erro ao consultar resumos diários", sessao -> sessao.createQuery(
                "from ResumoDiarioMeteorologico r where r.estacaoId = :estacaoId and r.tipo = :tipo and r.data between :inicio and :fim order by r.data",
                ResumoDiarioMeteorologico.class).setParameter("estacaoId", estacaoId)
                .setParameter("tipo", TipoResumoDiario.HISTORICO).setParameter("inicio", inicio).setParameter("fim", fim).getResultList());
    }

    @Override
    public List<ResumoDiarioMeteorologico> buscarPrevisoes(Long estacaoId, LocalDate aPartirDe, int limite) {
        if (limite < 1) throw new IllegalArgumentException("O limite deve ser maior que zero");
        return OperacaoHibernate.consultar("Erro ao consultar previsões", sessao -> sessao.createQuery(
                "from ResumoDiarioMeteorologico r where r.estacaoId = :estacaoId and r.tipo = :tipo and r.data >= :data order by r.data",
                ResumoDiarioMeteorologico.class).setParameter("estacaoId", estacaoId)
                .setParameter("tipo", TipoResumoDiario.PREVISAO).setParameter("data", aPartirDe).setMaxResults(limite).getResultList());
    }

    @Override
    public int removerPrevisoesAnterioresA(Long estacaoId, LocalDate data) {
        return OperacaoHibernate.executarTransacao("Erro ao limpar previsões antigas", sessao -> sessao
                .createMutationQuery("delete from ResumoDiarioMeteorologico r where r.estacaoId = :estacaoId and r.tipo = :tipo and r.data < :data")
                .setParameter("estacaoId", estacaoId).setParameter("tipo", TipoResumoDiario.PREVISAO).setParameter("data", data).executeUpdate());
    }

    private record Chave(LocalDate data, TipoResumoDiario tipo) {
        static Chave de(ResumoDiarioMeteorologico resumo) { return new Chave(resumo.getData(), resumo.getTipo()); }
    }

    private static void copiar(ResumoDiarioMeteorologico origem, ResumoDiarioMeteorologico destino) {
        destino.setTemperaturaMinima(origem.getTemperaturaMinima());
        destino.setTemperaturaMaxima(origem.getTemperaturaMaxima());
        destino.setTemperaturaMedia(origem.getTemperaturaMedia());
        destino.setUmidadeMedia(origem.getUmidadeMedia());
        destino.setPrecipitacaoTotal(origem.getPrecipitacaoTotal());
        destino.setProbabilidadeChuvaMaxima(origem.getProbabilidadeChuvaMaxima());
        destino.setVentoMaximo(origem.getVentoMaximo());
        destino.setCodigoClima(origem.getCodigoClima());
        destino.setFonteDados(origem.getFonteDados());
        destino.setAtualizadoEm(origem.getAtualizadoEm());
    }

    private static void validar(Long estacaoId, ResumoDiarioMeteorologico resumo) {
        if (estacaoId == null || resumo == null || !estacaoId.equals(resumo.getEstacaoId()) || resumo.getData() == null || resumo.getTipo() == null) {
            throw new IllegalArgumentException("Estação, data e tipo do resumo são obrigatórios");
        }
    }
}
