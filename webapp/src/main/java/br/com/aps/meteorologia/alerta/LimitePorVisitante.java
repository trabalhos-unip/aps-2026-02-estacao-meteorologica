package br.com.aps.meteorologia.alerta;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/** Quantos pedidos de inscrição cada endereço de rede pode fazer por minuto. Fica só na memória. */
@Component
public class LimitePorVisitante {

    private static final long MINUTO_MS = 60_000;

    private final int porMinuto;
    private final Clock relogio;
    private final Map<String, Integer> pedidos = new HashMap<>();
    private long minutoAtual;

    @Autowired
    public LimitePorVisitante(@Value("${alerta.pedidos-por-minuto}") int porMinuto) {
        this(porMinuto, Clock.systemUTC());
    }

    LimitePorVisitante(int porMinuto, Clock relogio) {
        this.porMinuto = porMinuto;
        this.relogio = relogio;
    }

    public synchronized boolean permitir(String visitante) {
        long minuto = relogio.millis() / MINUTO_MS;
        if (minuto != minutoAtual) {
            minutoAtual = minuto;
            pedidos.clear(); // o mapa nunca guarda mais do que um minuto de endereços
        }
        return pedidos.merge(visitante, 1, Integer::sum) <= porMinuto;
    }
}
