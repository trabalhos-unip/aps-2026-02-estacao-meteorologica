package br.com.aps.meteorologia.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SkyAndWindTest {

    @Test
    public void namesTheApprovedStates() {
        assertEquals(new Sky("Sol", "Sol", Sky.Palette.SUN), sky(13, 5, 0));
        assertEquals(new Sky("Chuva", "Chuva", Sky.Palette.RAIN), sky(16, 85, 63));
        assertEquals(new Sky("Céu limpo", "Limpo", Sky.Palette.NIGHT_CLEAR), sky(21, 0, 0));
    }

    @Test
    public void highRainChanceWinsOverAClearCode() {
        assertEquals("Pode chover", sky(13, 50, 1).label());
        assertEquals("Talvez garoe", sky(13, 25, 1).label());
        assertEquals("Sol", sky(13, 24, 1).label());
    }

    @Test
    public void rainAtNightStaysDarkAndWithoutStars() {
        assertEquals(Sky.Palette.NIGHT, sky(22, 90, 95).palette());
        assertEquals(Sky.Palette.NIGHT, sky(22, 0, 3).palette());
    }

    @Test
    public void unknownCodeAndMissingChanceStillHaveAName() {
        assertEquals("Tempo firme", Sky.of(new Reading(13, 20, null, null, null, -1)).label());
    }

    @Test
    public void windsockColorsFollowTheWarningLevels() {
        int blue = 0xFF2F7BDC;
        assertEquals(blue, Windsock.color(39, blue));
        assertEquals(Windsock.YELLOW, Windsock.color(40, blue));
        assertEquals(Windsock.YELLOW, Windsock.color(60, blue));
        assertEquals(Windsock.ORANGE, Windsock.color(61, blue));
        assertEquals(Windsock.ORANGE, Windsock.color(100, blue));
        assertEquals(Windsock.RED, Windsock.color(101, blue));
    }

    @Test
    public void windsockRisesWithTheWind() {
        assertEquals(44, Windsock.droop(6), .01);
        assertEquals(38, Windsock.droop(8), .01);
        assertEquals(8, Windsock.droop(24), .01);
        assertEquals(0, Windsock.droop(120), .01);
        for (int speed = 1; speed <= 60; speed++) assertTrue(Windsock.droop(speed) <= Windsock.droop(speed - 1));
    }

    private static Sky sky(int clock, int chance, int code) {
        return Sky.of(new Reading(clock, 25, 50, chance, 10, code));
    }
}
