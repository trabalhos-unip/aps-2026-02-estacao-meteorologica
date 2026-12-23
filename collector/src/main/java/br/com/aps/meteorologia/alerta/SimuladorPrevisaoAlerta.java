package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.Estacao;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;

/** Modo SIMULADO: todas as horas atingem os seis limites, para ver qualquer alerta sem esperar o tempo mudar. */
@Component
@ConditionalOnProperty(name = "coleta.modo", havingValue = "SIMULADO")
public class SimuladorPrevisaoAlerta implements FontePrevisaoAlerta {

    @Override
    public List<HoraPrevista> buscarPrevisaoAlerta(Estacao estacao) {
        LocalDateTime agora = LocalDateTime.now(ZoneId.of(estacao.getFusoHorario())).truncatedTo(ChronoUnit.HOURS);
        return IntStream.range(0, 24)
                .mapToObj(horas -> new HoraPrevista(agora.plusHours(horas), 25.0, 95, 72.0, 42.0, 6.0, 18)).toList();
    }
}
