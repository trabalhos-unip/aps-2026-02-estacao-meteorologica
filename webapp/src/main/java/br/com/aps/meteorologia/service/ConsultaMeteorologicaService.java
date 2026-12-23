package br.com.aps.meteorologia.service;

import br.com.aps.meteorologia.dao.ILeituraMeteorologicaDAO;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.LeituraMeteorologica;
import br.com.aps.meteorologia.model.ModoOperacao;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Caso de uso da consulta: valida os parâmetros e busca as leituras pelo DAO.
 * As leituras são sempre da cidade pedida (sem cidade, a padrão).
 * Em todos os métodos, {@code modoOperacao == null} significa "todos os modos" (REAL e SIMULADO).
 */
@Service
public class ConsultaMeteorologicaService {

    /** Limite de registros por consulta, para a página não pedir o banco inteiro. */
    public static final int LIMITE_MAXIMO = 1000;
    /** Período máximo de uma consulta por intervalo de datas. */
    public static final Duration PERIODO_MAXIMO = Duration.ofDays(31);

    private final ILeituraMeteorologicaDAO leituraMeteorologicaDAO;
    private final EstacoesEmUsoService estacoes;

    public ConsultaMeteorologicaService(ILeituraMeteorologicaDAO leituraMeteorologicaDAO, EstacoesEmUsoService estacoes) {
        this.leituraMeteorologicaDAO = leituraMeteorologicaDAO;
        this.estacoes = estacoes;
    }

    public Optional<LeituraMeteorologica> buscarUltima(String cidade, String estado, ModoOperacao modoOperacao) {
        return leituraMeteorologicaDAO.buscarUltima(estacaoId(cidade, estado), modoOperacao);
    }

    /** Últimas leituras em ordem cronológica (da mais antiga para a mais recente). */
    public List<LeituraMeteorologica> buscarUltimas(String cidade, String estado, int limite, ModoOperacao modoOperacao) {
        validarLimite(limite);
        return leituraMeteorologicaDAO.buscarUltimas(estacaoId(cidade, estado), limite, modoOperacao);
    }

    /**
     * Leituras do período em ordem cronológica. O período não pode passar de {@link #PERIODO_MAXIMO}
     * e, se houver mais que {@code limite} leituras, são devolvidas as mais recentes do período.
     */
    public List<LeituraMeteorologica> buscarPorPeriodo(String cidade, String estado, LocalDateTime dataInicio, LocalDateTime dataFim,
                                                       ModoOperacao modoOperacao, int limite) {
        if (dataInicio == null || dataFim == null) {
            throw new IllegalArgumentException("Data de início e data de fim são obrigatórias");
        }
        if (dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("A data de início deve ser anterior à data de fim");
        }
        if (Duration.between(dataInicio, dataFim).compareTo(PERIODO_MAXIMO) > 0) {
            throw new IllegalArgumentException("O período consultado não pode passar de " + PERIODO_MAXIMO.toDays() + " dias");
        }
        validarLimite(limite);
        return leituraMeteorologicaDAO.buscarPorPeriodo(estacaoId(cidade, estado), dataInicio, dataFim, modoOperacao, limite);
    }

    public long contarTodas() {
        return leituraMeteorologicaDAO.contarTodas();
    }

    private static void validarLimite(int limite) {
        if (limite < 1 || limite > LIMITE_MAXIMO) {
            throw new IllegalArgumentException("O limite deve estar entre 1 e " + LIMITE_MAXIMO);
        }
    }

    private Long estacaoId(String cidade, String estado) {
        return estacoes.localizar(cidade, estado).map(Estacao::getId).orElse(null);
    }
}
