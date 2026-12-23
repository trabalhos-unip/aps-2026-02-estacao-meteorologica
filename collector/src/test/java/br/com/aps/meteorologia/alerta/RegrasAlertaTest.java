package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.TipoAlerta;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Cada limite, com um valor logo abaixo e outro em cima, e as janelas de horário. */
class RegrasAlertaTest {

    private static final LocalDateTime TARDE = LocalDateTime.of(2026, 12, 23, 14, 20);
    private static final LocalDateTime MANHA = LocalDateTime.of(2026, 12, 23, 7, 5);
    private static final LocalDateTime NOITE = LocalDateTime.of(2026, 12, 23, 20, 5);

    private static List<TipoAlerta> tipos(LocalDateTime agora, HoraPrevista... horas) {
        return RegrasAlerta.avaliar(List.of(horas), agora).stream().map(AlertaPrevisto::tipo).toList();
    }

    private static HoraPrevista chuva(LocalDateTime hora, Double mm) { return new HoraPrevista(hora, mm, null, null, null, null, null); }
    private static HoraPrevista codigo(LocalDateTime hora, int codigo) { return new HoraPrevista(hora, null, codigo, null, null, null, null); }
    private static HoraPrevista rajada(LocalDateTime hora, double kmh) { return new HoraPrevista(hora, null, null, kmh, null, null, null); }
    private static HoraPrevista sensacao(LocalDateTime hora, double graus) { return new HoraPrevista(hora, null, null, null, graus, null, null); }
    private static HoraPrevista temperatura(LocalDateTime hora, double graus) { return new HoraPrevista(hora, null, null, null, null, graus, null); }
    private static HoraPrevista umidade(LocalDateTime hora, int valor) { return new HoraPrevista(hora, null, null, null, null, null, valor); }

    @Test
    void perigoImediatoRespeitaCadaLimite() {
        LocalDateTime proxima = TARDE.withHour(16).withMinute(0);
        assertThat(tipos(TARDE, chuva(proxima, 19.9))).isEmpty();
        assertThat(tipos(TARDE, chuva(proxima, 20.0))).containsExactly(TipoAlerta.CHUVA_FORTE);
        assertThat(tipos(TARDE, codigo(proxima, 82))).isEmpty();
        assertThat(tipos(TARDE, codigo(proxima, 95))).containsExactly(TipoAlerta.TEMPESTADE);
        assertThat(tipos(TARDE, rajada(proxima, 60))).isEmpty();
        assertThat(tipos(TARDE, rajada(proxima, 60.1))).containsExactly(TipoAlerta.VENTO_FORTE);
        assertThat(tipos(TARDE, chuva(proxima, null))).isEmpty();
    }

    @Test
    void perigoImediatoOlhaSoAsProximasTresHoras() {
        LocalDateTime base = TARDE.withMinute(0);
        assertThat(tipos(TARDE, chuva(base, 40.0))).isEmpty();
        assertThat(tipos(TARDE, chuva(base.plusHours(1), 40.0))).containsExactly(TipoAlerta.CHUVA_FORTE);
        assertThat(tipos(TARDE, chuva(base.plusHours(3), 40.0))).containsExactly(TipoAlerta.CHUVA_FORTE);
        assertThat(tipos(TARDE, chuva(base.plusHours(4), 40.0))).isEmpty();
    }

    @Test
    void calorEArSecoSaemSoDeManhaEValemParaODiaTodo() {
        LocalDateTime tarde = MANHA.withHour(15).withMinute(0);
        assertThat(tipos(MANHA, sensacao(tarde, 41), umidade(tarde, 20))).containsExactly(TipoAlerta.CALOR_FORTE, TipoAlerta.AR_SECO);
        assertThat(tipos(MANHA, sensacao(tarde, 40.9), umidade(tarde, 21))).isEmpty();
        assertThat(tipos(MANHA, sensacao(tarde.plusDays(1), 45))).isEmpty();
        assertThat(tipos(MANHA.withHour(6), sensacao(tarde, 45))).isEmpty();
        assertThat(tipos(MANHA.withHour(9), sensacao(tarde, 45))).isEmpty();
    }

    @Test
    void frioSaiSoDeNoiteEValeParaAMadrugadaSeguinte() {
        LocalDateTime madrugada = LocalDateTime.of(2026, 12, 24, 5, 0);
        assertThat(tipos(NOITE, temperatura(madrugada, 8))).containsExactly(TipoAlerta.FRIO_FORTE);
        assertThat(tipos(NOITE, temperatura(madrugada, 8.1))).isEmpty();
        assertThat(tipos(NOITE, temperatura(madrugada.withHour(20), 5))).isEmpty();
        assertThat(tipos(TARDE, temperatura(madrugada, 2))).isEmpty();
    }

    @Test
    void guardaAPrimeiraHoraEOValorMaisForte() {
        LocalDateTime base = TARDE.withMinute(0);
        assertThat(RegrasAlerta.avaliar(List.of(chuva(base.plusHours(3), 45.0), chuva(base.plusHours(2), 22.0)), TARDE))
                .containsExactly(new AlertaPrevisto(TipoAlerta.CHUVA_FORTE, base.plusHours(2), 45.0));
        LocalDateTime madrugada = LocalDateTime.of(2026, 12, 24, 3, 0);
        assertThat(RegrasAlerta.avaliar(List.of(temperatura(madrugada, 7.0), temperatura(madrugada.plusHours(2), 4.0)), NOITE))
                .containsExactly(new AlertaPrevisto(TipoAlerta.FRIO_FORTE, madrugada, 4.0));
    }

    @Test
    void mensagemJuntaOsAlertasComOMaisGraveNoTitulo() {
        LocalDateTime hora = LocalDateTime.of(2026, 12, 23, 16, 0);
        MensagemAlerta tres = MensagemAlerta.criar("Sorocaba", List.of(new AlertaPrevisto(TipoAlerta.TEMPESTADE, hora, 95),
                new AlertaPrevisto(TipoAlerta.CHUVA_FORTE, hora, 24.6), new AlertaPrevisto(TipoAlerta.VENTO_FORTE, hora, 72)));
        assertThat(tres.titulo()).isEqualTo("Previsão de tempestade em Sorocaba");
        assertThat(tres.texto()).isEqualTo("Risco de raios por volta das 16h. Fique em lugar fechado."
                + " Também: chuva de até 25 mm em uma hora e rajadas de até 72 km/h.");
        MensagemAlerta uma = MensagemAlerta.criar("Natal", List.of(new AlertaPrevisto(TipoAlerta.VENTO_FORTE, hora.withHour(1), 80)));
        assertThat(uma.texto()).startsWith("Rajadas de até 80 km/h por volta da 1h.").doesNotContain("Também");
    }
}
