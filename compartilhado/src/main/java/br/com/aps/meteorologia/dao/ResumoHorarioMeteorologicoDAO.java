package br.com.aps.meteorologia.dao;

import br.com.aps.meteorologia.model.ResumoHorarioMeteorologico;

import java.time.LocalDateTime;
import java.util.List;

public interface ResumoHorarioMeteorologicoDAO {
    /**
     * Grava a série inteira de uma estação em uma única transação: ou entra tudo, ou não entra nada.
     * Quem consulta nunca vê a série pela metade.
     */
    void salvarOuAtualizarTodos(Long estacaoId, List<ResumoHorarioMeteorologico> resumos);
    List<ResumoHorarioMeteorologico> buscarHistorico(Long estacaoId, LocalDateTime inicio, LocalDateTime fim);
    List<ResumoHorarioMeteorologico> buscarPrevisoes(Long estacaoId, LocalDateTime inicio, LocalDateTime fim);
    int removerPrevisoesAnterioresA(Long estacaoId, LocalDateTime dataHora);
}
