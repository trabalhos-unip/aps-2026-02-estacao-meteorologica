package br.com.aps.meteorologia.service;

import br.com.aps.meteorologia.model.Estacao;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Quando cada estação deve ser atualizada de novo. Cada cidade tem o próprio prazo. */
public final class AgendaPorEstacao {

    /** Depois de uma falha, tenta de novo antes do intervalo normal, mas sem insistir a cada segundo. */
    private static final Duration ESPERA_APOS_FALHA = Duration.ofSeconds(30);

    private final Duration intervalo;
    private final Map<Long, Instant> proximas = new ConcurrentHashMap<>();

    public AgendaPorEstacao(Duration intervalo) {
        this.intervalo = intervalo;
    }

    /** A estação mais atrasada. Uma cidade nunca atualizada passa na frente, porque há alguém esperando por ela. */
    public Optional<Estacao> proxima(List<Estacao> estacoes, Instant agora) {
        return estacoes.stream().filter(estacao -> !prazo(estacao).isAfter(agora)).min(Comparator.comparing(this::prazo));
    }

    public void concluir(Long estacaoId, Instant agora) {
        proximas.put(estacaoId, agora.plus(intervalo));
    }

    public void adiar(Long estacaoId, Instant agora) {
        proximas.put(estacaoId, agora.plus(intervalo.compareTo(ESPERA_APOS_FALHA) < 0 ? intervalo : ESPERA_APOS_FALHA));
    }

    private Instant prazo(Estacao estacao) {
        return proximas.getOrDefault(estacao.getId(), Instant.MIN);
    }
}
