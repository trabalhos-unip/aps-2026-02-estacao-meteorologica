package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ForecastTest {

    private static final String HOURS = """
            [{"dataHora":"2026-12-24T16:00:00","temperatura":33.8,"umidadeRelativa":59,"probabilidadeChuva":6,"velocidadeVento":5.5,"codigoClima":3},
             {"dataHora":"2026-12-24T17:00:00","temperatura":-0.4,"umidadeRelativa":null,"probabilidadeChuva":null,"velocidadeVento":null,"codigoClima":null},
             {"dataHora":"2026-12-24T18:00:00","temperatura":null}]""";

    private final Forecast forecast = new Forecast(HOURS, "America/Sao_Paulo");

    @Test
    public void usesTheClockOfTheCity() {
        assertEquals(new Reading(16, 33.8, 59, 6, 6, 3), forecast.at(Instant.parse("2026-12-24T19:59:59Z")));
        Forecast manaus = new Forecast(HOURS, "America/Manaus");
        assertEquals(16, manaus.at(Instant.parse("2026-12-24T20:00:00Z")).clock());
    }

    @Test
    public void keepsMissingMeasuresEmptyInsteadOfZero() {
        assertEquals(new Reading(17, -0.4, null, null, null, -1), forecast.at(Instant.parse("2026-12-24T20:10:00Z")));
    }

    @Test
    public void hasNoReadingWithoutTemperatureOrOutsideTheSavedHours() {
        assertNull(forecast.at(Instant.parse("2026-12-24T21:00:00Z")));
        assertNull(forecast.at(Instant.parse("2026-12-26T19:00:00Z")));
        assertNull(new Forecast("<html>", "America/Sao_Paulo").at(Instant.parse("2026-12-24T19:00:00Z")));
    }

    @Test
    public void nightFollowsTheSite() {
        assertTrue(at(5).isNight());
        assertTrue(!at(6).isNight());
        assertTrue(!at(18).isNight());
        assertTrue(at(19).isNight());
    }

    private static Reading at(int clock) {
        return new Reading(clock, 20, null, null, null, 0);
    }
}
