package br.com.aps.meteorologia.dao;

import br.com.aps.meteorologia.model.Estacao;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistência para o cadastro de estações meteorológicas.
 * Várias estações podem estar em uso ao mesmo tempo: uma para cada cidade aberta por algum visitante.
 */
public interface IEstacaoDAO {

    /** Cria ou atualiza a estação da cidade e a coloca em uso, sem alterar as outras. */
    Estacao salvarEAtivar(String cidade, String estado, double latitude, double longitude, String fusoHorario);

    Optional<Estacao> buscarPorCidadeEEstado(String cidade, String estado);

    /** Estações que o coletor deve manter atualizadas. */
    List<Estacao> buscarAtivas();

    void definirAtiva(Long id, boolean ativa);
}
