package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.function.IntFunction;
import org.junit.Test;

public class MoonAndTomorrowTest {

    /** Datas do calendário lunar de 2026 (horário universal). */
    @Test
    public void followsTheLunarCalendar() {
        assertEquals(Moon.Name.FULL, Moon.at(Instant.parse("2026-12-24T01:28:00Z")).name());
        assertEquals(Moon.Name.NEW, Moon.at(Instant.parse("2026-08-12T17:37:00Z")).name());
        assertEquals(Moon.Name.WAXING, Moon.at(Instant.parse("2026-12-17T05:43:00Z")).name());
        assertEquals(Moon.Name.WANING, Moon.at(Instant.parse("2026-12-30T18:59:00Z")).name());
        assertEquals(50, Moon.at(Instant.parse("2026-12-30T18:59:00Z")).lit(), 8);
    }

    @Test
    public void comparesTheHighestOfBothDays() {
        Reading[] today = day(hour -> reading(hour, hour == 14 ? 30.4 : 20, 0, 0));
        Tomorrow cooler = Tomorrow.of(today, day(hour -> reading(hour, hour == 15 ? 24.6 : 18, 0, 0)));
        assertEquals(new Tomorrow(-5, Tomorrow.Outlook.SUNNY, 0), cooler);
        assertEquals(0, Tomorrow.of(today, today).difference());
        assertNull(Tomorrow.of(today, new Reading[24]));
    }

    @Test
    public void saysWhenTheRainStarts() {
        assertEquals(new Tomorrow(0, Tomorrow.Outlook.RAIN_FROM, 16), Tomorrow.of(day(hour -> reading(hour, 20, 0, 0)), day(hour -> reading(hour, 20, hour >= 16 ? 60 : 30, 3))));
        assertEquals(Tomorrow.Outlook.RAIN_EARLY, sky(hour -> reading(hour, 20, 90, 63)));
        assertEquals(Tomorrow.Outlook.DRIZZLE_FROM, sky(hour -> reading(hour, 20, hour >= 9 ? 30 : 0, 3)));
        // chuva só de madrugada não atrapalha o dia
        assertEquals(Tomorrow.Outlook.CLOUDY, sky(hour -> reading(hour, 20, hour < 5 ? 90 : 0, 3)));
        assertEquals(Tomorrow.Outlook.SUN_AND_CLOUDS, sky(hour -> reading(hour, 20, 0, 2)));
        assertTrue(Tomorrow.warmest(new Reading[24]) < 0);
    }

    private static Tomorrow.Outlook sky(IntFunction<Reading> hours) {
        return Tomorrow.of(day(hours), day(hours)).sky();
    }

    private static Reading[] day(IntFunction<Reading> hours) {
        return java.util.stream.IntStream.range(0, 24).mapToObj(hours).toArray(Reading[]::new);
    }

    private static Reading reading(int hour, double temperature, int rainChance, int code) {
        return new Reading(hour, temperature, 60, rainChance, 5, code);
    }
}
