package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.IntPredicate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class WeekAndRainTest {

    /** Quinta-feira. */
    private static final LocalDateTime MIDNIGHT = LocalDateTime.parse("2026-12-24T00:00");
    private static final int WEEK = 7 * 24;

    @Test
    public void saysWhenTheRainStartsAndStops() {
        assertEquals(rain(Rain.When.SOON, 18), rain(13, hour -> hour >= 18 && hour < 20));
        assertEquals(rain(Rain.When.LATER, 24 + 2), rain(13, hour -> hour == 24 + 2));
        assertEquals(rain(Rain.When.LATER, 5 * 24 + 9), rain(13, hour -> hour >= 5 * 24 + 9));
        assertEquals(rain(Rain.When.NOW, 19), rain(16, hour -> hour >= 15 && hour < 19));
        assertEquals(new Rain(Rain.When.NONE, null), rain(16, hour -> hour < 16));
        assertEquals(new Rain(Rain.When.NOW, null), rain(16, hour -> true));
    }

    @Test
    public void atNightThePeriodGoesUntilDawn() {
        assertEquals(rain(Rain.When.SOON, 24 + 2), rain(21, hour -> hour == 24 + 2));
        assertEquals(rain(Rain.When.LATER, 24 + 14), rain(21, hour -> hour == 24 + 14));
        assertEquals(rain(Rain.When.LATER, 14), rain(2, hour -> hour == 14));
    }

    @Test
    public void aSingleDryHourIsNotTheEndOfTheRain() {
        assertEquals(rain(Rain.When.NOW, 20), rain(16, hour -> hour < 20 && hour != 18));
    }

    @Test
    public void eachDayHasItsRangeAndItsSky() {
        List<Week.Day> week = Week.of(forecast(WEEK, hour -> hour == 24 + 15 || hour == 48 + 3), MIDNIGHT.plusHours(10));
        assertEquals(7, week.size());
        assertEquals(new Week.Day(DayOfWeek.THURSDAY, 10, 33, Week.Sky.SUN), week.get(0));
        assertEquals(Week.Sky.RAIN, week.get(1).sky());
        // chuva só de madrugada não marca o dia
        assertEquals(Week.Sky.SUN, week.get(2).sky());
    }

    @Test
    public void rainThatAlreadyPassedTodayDoesNotCount() {
        Forecast forecast = forecast(WEEK, hour -> hour == 8);
        assertEquals(Week.Sky.RAIN, Week.of(forecast, MIDNIGHT.plusHours(7)).get(0).sky());
        assertEquals(Week.Sky.SUN, Week.of(forecast, MIDNIGHT.plusHours(12)).get(0).sky());
    }

    @Test
    public void showsOnlyCompleteDaysAndNothingWithTooFew() {
        assertEquals(4, Week.of(forecast(4 * 24 + 5, hour -> false), MIDNIGHT.plusHours(12)).size());
        assertTrue(Week.of(forecast(2 * 24, hour -> false), MIDNIGHT.plusHours(12)).isEmpty());
    }

    private static Rain rain(Rain.When when, int hour) {
        return new Rain(when, MIDNIGHT.plusHours(hour));
    }

    private static Rain rain(int clock, IntPredicate wet) {
        Reading now = new Reading(clock, 20, 60, wet.test(clock) ? 80 : 0, 5, 0);
        return Rain.of(forecast(WEEK, wet), now, MIDNIGHT.plusHours(clock).plusMinutes(20));
    }

    /** Temperatura igual à hora mais 10. */
    private static Forecast forecast(int count, IntPredicate wet) {
        StringBuilder hours = new StringBuilder("[");
        for (int hour = 0; hour < count; hour++) {
            if (hour > 0) hours.append(',');
            hours.append(String.format("{\"dataHora\":\"%s:00\",\"temperatura\":%d,\"probabilidadeChuva\":%d,\"codigoClima\":0}",
                    MIDNIGHT.plusHours(hour), 10 + hour % 24, wet.test(hour) ? 80 : 0));
        }
        return new Forecast(hours + "]", "UTC", null, null);
    }
}
