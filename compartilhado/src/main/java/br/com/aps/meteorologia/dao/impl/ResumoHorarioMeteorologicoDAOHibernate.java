package br.com.aps.meteorologia.dao.impl;

import br.com.aps.meteorologia.dao.ResumoHorarioMeteorologicoDAO;
import br.com.aps.meteorologia.model.ResumoHorarioMeteorologico;
import br.com.aps.meteorologia.model.TipoResumoDiario;
import org.hibernate.Session;
import org.hibernate.query.MutationQuery;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** Persistência idempotente da série horária da Open-Meteo, isolada por estação. */
public class ResumoHorarioMeteorologicoDAOHibernate implements ResumoHorarioMeteorologicoDAO {
    private static final int LINHAS_POR_COMANDO = 120;
    private static final String INSERIR = "insert into resumo_horario_meteorologico (estacao_id, data_hora_referencia, tipo, "
            + "temperatura, umidade_relativa, precipitacao, chuva, probabilidade_chuva, velocidade_vento, codigo_clima, "
            + "fonte_dados, atualizado_em) values ";
    private static final String ATUALIZAR = " on duplicate key update temperatura = values(temperatura), "
            + "umidade_relativa = values(umidade_relativa), precipitacao = values(precipitacao), chuva = values(chuva), "
            + "probabilidade_chuva = values(probabilidade_chuva), velocidade_vento = values(velocidade_vento), "
            + "codigo_clima = values(codigo_clima), fonte_dados = values(fonte_dados), atualizado_em = values(atualizado_em)";

    @Override
    public void salvarOuAtualizarTodos(Long estacaoId, List<ResumoHorarioMeteorologico> resumos) {
        resumos.forEach(resumo -> validar(estacaoId, resumo));
        if (resumos.isEmpty()) return;
        OperacaoHibernate.executarTransacao("Erro ao salvar os resumos horários", sessao -> {
            for (int inicio = 0; inicio < resumos.size(); inicio += LINHAS_POR_COMANDO) {
                gravar(sessao, resumos.subList(inicio, Math.min(inicio + LINHAS_POR_COMANDO, resumos.size())));
            }
            return null;
        });
    }

    /**
     * Um comando para várias linhas: a chave única (estação, data/hora, tipo) decide entre inserir e atualizar.
     * É SQL nativo porque, com id IDENTITY, o Hibernate enviaria um INSERT por linha. Os parâmetros continuam
     * passando pelo Hibernate para as datas serem convertidas do mesmo jeito que nas consultas.
     */
    private static void gravar(Session sessao, List<ResumoHorarioMeteorologico> linhas) {
        String valores = String.join(",", Collections.nCopies(linhas.size(), "(?,?,?,?,?,?,?,?,?,?,?,?)"));
        MutationQuery comando = sessao.createNativeMutationQuery(INSERIR + valores + ATUALIZAR);
        int posicao = 0;
        for (ResumoHorarioMeteorologico linha : linhas) {
            comando.setParameter(++posicao, linha.getEstacaoId(), Long.class);
            comando.setParameter(++posicao, linha.getDataHora(), LocalDateTime.class);
            comando.setParameter(++posicao, linha.getTipo().name(), String.class);
            comando.setParameter(++posicao, linha.getTemperatura(), Double.class);
            comando.setParameter(++posicao, linha.getUmidadeRelativa(), Integer.class);
            comando.setParameter(++posicao, linha.getPrecipitacao(), Double.class);
            comando.setParameter(++posicao, linha.getChuva(), Double.class);
            comando.setParameter(++posicao, linha.getProbabilidadeChuva(), Integer.class);
            comando.setParameter(++posicao, linha.getVelocidadeVento(), Double.class);
            comando.setParameter(++posicao, linha.getCodigoClima(), Integer.class);
            comando.setParameter(++posicao, linha.getFonteDados(), String.class);
            comando.setParameter(++posicao, linha.getAtualizadoEm(), LocalDateTime.class);
        }
        comando.executeUpdate();
    }

    @Override
    public List<ResumoHorarioMeteorologico> buscarHistorico(Long estacaoId, LocalDateTime inicio, LocalDateTime fim) {
        return OperacaoHibernate.consultar("Erro ao consultar resumos horários", sessao -> sessao.createQuery(
                "from ResumoHorarioMeteorologico r where r.estacaoId = :estacaoId and r.tipo = :tipo and r.dataHora between :inicio and :fim order by r.dataHora",
                ResumoHorarioMeteorologico.class).setParameter("estacaoId", estacaoId)
                .setParameter("tipo", TipoResumoDiario.HISTORICO).setParameter("inicio", inicio).setParameter("fim", fim).getResultList());
    }

    @Override
    public List<ResumoHorarioMeteorologico> buscarPrevisoes(Long estacaoId, LocalDateTime inicio, LocalDateTime fim) {
        return OperacaoHibernate.consultar("Erro ao consultar previsões horárias", sessao -> sessao.createQuery(
                "from ResumoHorarioMeteorologico r where r.estacaoId = :estacaoId and r.tipo = :tipo and r.dataHora between :inicio and :fim order by r.dataHora",
                ResumoHorarioMeteorologico.class).setParameter("estacaoId", estacaoId)
                .setParameter("tipo", TipoResumoDiario.PREVISAO).setParameter("inicio", inicio).setParameter("fim", fim).getResultList());
    }

    @Override
    public int removerPrevisoesAnterioresA(Long estacaoId, LocalDateTime dataHora) {
        return OperacaoHibernate.executarTransacao("Erro ao limpar previsões horárias antigas", sessao -> sessao
                .createMutationQuery("delete from ResumoHorarioMeteorologico r where r.estacaoId = :estacaoId and r.tipo = :tipo and r.dataHora < :dataHora")
                .setParameter("estacaoId", estacaoId).setParameter("tipo", TipoResumoDiario.PREVISAO).setParameter("dataHora", dataHora).executeUpdate());
    }

    private static void validar(Long estacaoId, ResumoHorarioMeteorologico resumo) {
        if (estacaoId == null || resumo == null || !estacaoId.equals(resumo.getEstacaoId()) || resumo.getDataHora() == null || resumo.getTipo() == null) {
            throw new IllegalArgumentException("Estação, data/hora e tipo do resumo são obrigatórios");
        }
    }
}
