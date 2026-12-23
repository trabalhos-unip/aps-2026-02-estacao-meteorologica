package br.com.aps.meteorologia.dao;

import br.com.aps.meteorologia.model.LeituraMeteorologica;
import br.com.aps.meteorologia.model.ModoOperacao;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistência das leituras meteorológicas.
 * O valor {@code null} em {@code modoOperacao} inclui os modos REAL e SIMULADO e, em {@code estacaoId}, todas as estações.
 */
public interface ILeituraMeteorologicaDAO {

    LeituraMeteorologica salvar(LeituraMeteorologica leitura);

    Optional<LeituraMeteorologica> buscarUltima(Long estacaoId, ModoOperacao modoOperacao);

    List<LeituraMeteorologica> buscarUltimas(Long estacaoId, int limite, ModoOperacao modoOperacao);

    List<LeituraMeteorologica> buscarPorPeriodo(Long estacaoId, LocalDateTime dataInicio, LocalDateTime dataFim,
                                                ModoOperacao modoOperacao, int limite);

    long contarTodas();

    default Optional<LeituraMeteorologica> buscarUltima(ModoOperacao modoOperacao) {
        return buscarUltima(null, modoOperacao);
    }

    default Optional<LeituraMeteorologica> buscarUltima() {
        return buscarUltima(null, null);
    }

    default List<LeituraMeteorologica> buscarUltimas(int limite, ModoOperacao modoOperacao) {
        return buscarUltimas(null, limite, modoOperacao);
    }

    default List<LeituraMeteorologica> buscarUltimas(int limite) {
        return buscarUltimas(null, limite, null);
    }

    default List<LeituraMeteorologica> buscarPorPeriodo(LocalDateTime dataInicio, LocalDateTime dataFim,
                                                        ModoOperacao modoOperacao, int limite) {
        return buscarPorPeriodo(null, dataInicio, dataFim, modoOperacao, limite);
    }

    default List<LeituraMeteorologica> buscarPorPeriodo(LocalDateTime dataInicio, LocalDateTime dataFim) {
        return buscarPorPeriodo(null, dataInicio, dataFim, null, Integer.MAX_VALUE);
    }
}
