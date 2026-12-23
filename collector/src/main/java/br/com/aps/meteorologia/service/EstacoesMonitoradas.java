package br.com.aps.meteorologia.service;

import br.com.aps.meteorologia.dao.IEstacaoDAO;
import br.com.aps.meteorologia.model.Estacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/** Cidades que o coletor atualiza: as abertas por algum visitante e, sempre, a padrão. */
@Component
public class EstacoesMonitoradas {

    private final IEstacaoDAO estacoes;
    private final String cidadePadrao;
    private final String estadoPadrao;
    private final double latitude;
    private final double longitude;
    private final String fusoHorario;

    public EstacoesMonitoradas(IEstacaoDAO estacoes, @Value("${estacao.cidade}") String cidadePadrao,
                               @Value("${estacao.estado}") String estadoPadrao, @Value("${openmeteo.latitude}") double latitude,
                               @Value("${openmeteo.longitude}") double longitude, @Value("${openmeteo.timezone}") String fusoHorario) {
        this.estacoes = estacoes;
        this.cidadePadrao = cidadePadrao;
        this.estadoPadrao = estadoPadrao;
        this.latitude = latitude;
        this.longitude = longitude;
        this.fusoHorario = fusoHorario;
    }

    public List<Estacao> listar() {
        List<Estacao> ativas = estacoes.buscarAtivas();
        if (ativas.stream().anyMatch(this::ehPadrao)) return ativas;
        var padrao = estacoes.buscarPorCidadeEEstado(cidadePadrao, estadoPadrao);
        if (padrao.isPresent()) estacoes.definirAtiva(padrao.get().getId(), true);
        else estacoes.salvarEAtivar(cidadePadrao, estadoPadrao, latitude, longitude, fusoHorario);
        return estacoes.buscarAtivas();
    }

    private boolean ehPadrao(Estacao estacao) {
        return cidadePadrao.equalsIgnoreCase(estacao.getCidade()) && estadoPadrao.equalsIgnoreCase(estacao.getEstado());
    }
}
