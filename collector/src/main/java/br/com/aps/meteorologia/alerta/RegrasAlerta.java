package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.TipoAlerta;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Quando cada alerta dispara. Funções puras: recebem a previsão e a hora local, sem banco e sem rede.
 *
 * <p>Chuva, vento e umidade seguem faixas dos avisos do INMET; o calor usa o mesmo limite da aba Atividades;
 * o frio é escolha nossa.
 */
final class RegrasAlerta {

    static final double CHUVA_MM_POR_HORA = 20;
    static final double RAJADA_KMH = 60;
    static final double SENSACAO_CALOR = 41;
    static final double TEMPERATURA_FRIO = 8;
    static final int UMIDADE_AR_SECO = 20;
    private static final int TROVOADA_WMO = 95;

    private static final int HORAS_A_FRENTE = 3;
    private static final int AVISO_DA_MANHA = 7;
    private static final int AVISO_DA_NOITE = 20;
    /** Folga para o aviso diário não se perder se a consulta das 7h ou das 20h falhar. */
    private static final int JANELA_DO_AVISO_DIARIO = 2;
    private static final int FIM_DA_MADRUGADA = 9;

    private RegrasAlerta() {
    }

    /** Alertas que valem agora, do mais grave ao menos grave. */
    static List<AlertaPrevisto> avaliar(List<HoraPrevista> previsao, LocalDateTime agora) {
        List<AlertaPrevisto> alertas = new ArrayList<>();
        LocalDateTime horaAtual = agora.truncatedTo(ChronoUnit.HOURS);

        List<HoraPrevista> proximas = entre(previsao, horaAtual.plusHours(1), horaAtual.plusHours(HORAS_A_FRENTE));
        adicionar(alertas, TipoAlerta.TEMPESTADE, proximas, hora -> converter(hora.codigoClima()), codigo -> codigo >= TROVOADA_WMO, true);
        adicionar(alertas, TipoAlerta.CHUVA_FORTE, proximas, HoraPrevista::precipitacao, mm -> mm >= CHUVA_MM_POR_HORA, true);
        adicionar(alertas, TipoAlerta.VENTO_FORTE, proximas, HoraPrevista::rajadaVento, kmh -> kmh > RAJADA_KMH, true);

        if (dentroDaJanela(agora, AVISO_DA_MANHA)) {
            List<HoraPrevista> hoje = entre(previsao, horaAtual, agora.toLocalDate().atTime(23, 0));
            adicionar(alertas, TipoAlerta.CALOR_FORTE, hoje, HoraPrevista::sensacaoTermica, graus -> graus >= SENSACAO_CALOR, true);
            adicionar(alertas, TipoAlerta.AR_SECO, hoje, hora -> converter(hora.umidadeRelativa()), umidade -> umidade <= UMIDADE_AR_SECO, false);
        }
        if (dentroDaJanela(agora, AVISO_DA_NOITE)) {
            List<HoraPrevista> madrugada = entre(previsao, horaAtual.plusHours(1), agora.toLocalDate().plusDays(1).atTime(FIM_DA_MADRUGADA, 0));
            adicionar(alertas, TipoAlerta.FRIO_FORTE, madrugada, HoraPrevista::temperatura, graus -> graus <= TEMPERATURA_FRIO, false);
        }
        alertas.sort(Comparator.comparing(AlertaPrevisto::tipo));
        return alertas;
    }

    /** Tempo mínimo entre dois avisos do mesmo tipo na mesma cidade. */
    static Duration intervaloMinimo(TipoAlerta tipo) {
        // 20 h, e não 24: o aviso de hoje pode sair uns minutos antes do de ontem
        return ehImediato(tipo) ? Duration.ofHours(6) : Duration.ofHours(20);
    }

    /** Perigo das próximas horas, que toca a qualquer hora do dia. */
    static boolean ehImediato(TipoAlerta tipo) {
        return switch (tipo) {
            case TEMPESTADE, CHUVA_FORTE, VENTO_FORTE -> true;
            case CALOR_FORTE, FRIO_FORTE, AR_SECO -> false;
        };
    }

    /** Guarda a primeira hora em que o limite é atingido e o valor mais forte do período. */
    private static void adicionar(List<AlertaPrevisto> alertas, TipoAlerta tipo, List<HoraPrevista> horas,
                                  Function<HoraPrevista, Double> medida, Predicate<Double> atingeLimite, boolean maiorEhPior) {
        LocalDateTime inicio = null;
        double pior = 0;
        for (HoraPrevista hora : horas) {
            Double valor = medida.apply(hora);
            if (valor == null || !atingeLimite.test(valor)) continue;
            pior = inicio == null ? valor : maiorEhPior ? Math.max(pior, valor) : Math.min(pior, valor);
            if (inicio == null) inicio = hora.hora();
        }
        if (inicio != null) alertas.add(new AlertaPrevisto(tipo, inicio, pior));
    }

    private static List<HoraPrevista> entre(List<HoraPrevista> previsao, LocalDateTime de, LocalDateTime ate) {
        return previsao.stream().filter(hora -> !hora.hora().isBefore(de) && !hora.hora().isAfter(ate))
                .sorted(Comparator.comparing(HoraPrevista::hora)).toList();
    }

    private static boolean dentroDaJanela(LocalDateTime agora, int hora) {
        return agora.getHour() >= hora && agora.getHour() < hora + JANELA_DO_AVISO_DIARIO;
    }

    private static Double converter(Integer valor) {
        return valor == null ? null : valor.doubleValue();
    }
}
