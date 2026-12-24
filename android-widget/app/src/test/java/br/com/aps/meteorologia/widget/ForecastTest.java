package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ForecastTest {

    private static final String HOURS = """
            [{"dataHora":"2026-12-24T16:00:00","temperatura":33.8,"umidadeRelativa":59,"probabilidadeChuva":6,"velocidadeVento":5.5,"codigoClima":3},
             {"dataHora":"2026-12-24T17:00:00","temperatura":-0.4,"umidadeRelativa":null,"probabilidadeChuva":null,"velocidadeVento":null,"codigoClima":null},
             {"dataHora":"2026-12-24T18:00:00","temperatura":null}]""";

    private final Forecast forecast = new Forecast(HOURS, "America/Sao_Paulo", null, null);

    @Test
    public void usesTheClockOfTheCity() {
        assertEquals(new Reading(16, 33.8, 59, 6, 6, 3), forecast.at(Instant.parse("2026-12-24T19:59:59Z")));
        Forecast manaus = new Forecast(HOURS, "America/Manaus", null, null);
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
        assertNull(new Forecast("<html>", "America/Sao_Paulo", null, null).at(Instant.parse("2026-12-24T19:00:00Z")));
    }

    @Test
    public void theLiveReadingWinsWhileFreshAndRainChanceStaysFromTheForecast() {
        String live = "{\"dataHoraFonte\":\"2026-12-24T16:15:00\",\"temperatura\":31.4,\"umidadeRelativa\":44,\"velocidadeVento\":12.0,\"codigoClima\":2}";
        Forecast withLive = new Forecast(HOURS, "America/Sao_Paulo", live, null);
        assertEquals(new Reading(16, 31.4, 44, 6, 12, 2), withLive.at(Instant.parse("2026-12-24T19:30:00Z")));
        assertEquals(-0.4, withLive.at(Instant.parse("2026-12-24T20:15:00Z")).temperature(), 0);
        assertEquals(33.8, new Forecast(HOURS, "America/Sao_Paulo", "<html>", null).at(Instant.parse("2026-12-24T19:30:00Z")).temperature(), 0);
    }

    @Test
    public void showsTheDateOnlyWhenTheUpdateWasNotToday() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Instant updated = Instant.parse("2026-12-24T16:34:00Z");
        assertEquals("13:34", UpdateTime.label(updated, updated.plusSeconds(600), zone));
        assertEquals("24/12 13:34", UpdateTime.label(updated, updated.plusSeconds(86_400), zone));
        assertNull(UpdateTime.label(null, updated, zone));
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
