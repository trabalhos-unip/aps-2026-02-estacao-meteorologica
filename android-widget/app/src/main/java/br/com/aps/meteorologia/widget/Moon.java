package br.com.aps.meteorologia.widget;

import java.time.Duration;
import java.time.Instant;

/**
 * Fase da lua pelo ciclo médio, como no site.
 *
 * @param phase 0 é nova, 0,5 é cheia
 */
record Moon(double phase) {

    enum Name { NEW, WAXING, FULL, WANING }

    private static final Instant KNOWN_NEW_MOON = Instant.parse("2000-01-06T18:14:00Z");
    private static final double CYCLE_DAYS = 29.530588;

    static Moon at(Instant time) {
        double cycle = Duration.between(KNOWN_NEW_MOON, time).getSeconds() / (CYCLE_DAYS * 86_400);
        return new Moon(cycle - Math.floor(cycle));
    }

    /** Parte iluminada, de 0 a 100. */
    int lit() {
        return (int) Math.round((1 - Math.cos(phase * 2 * Math.PI)) * 50);
    }

    /** Cheia e nova duram uns três dias: é quando o olho não nota a diferença. */
    Name name() {
        if (lit() >= 97) return Name.FULL;
        if (lit() <= 3) return Name.NEW;
        return phase < .5 ? Name.WAXING : Name.WANING;
    }
}
