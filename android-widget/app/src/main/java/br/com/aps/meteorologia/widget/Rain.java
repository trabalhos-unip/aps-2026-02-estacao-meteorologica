package br.com.aps.meteorologia.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Se vai chover e quando.
 *
 * @param time hora em que a chuva começa ou, se já chove, em que ela para; nula sem previsão disso
 */
record Rain(When when, LocalDateTime time) {

    enum When {
        /** Trovoada nesta hora. */
        STORM_NOW,
        NOW,
        /** Ainda neste período: o dia de hoje ou, à noite, até o amanhecer. */
        SOON,
        /** Depois deste período. */
        LATER,
        NONE
    }

    private static final int DAYS = 7;
    private static final int DAWN = 6;

    static Rain of(Forecast forecast, Reading reading, LocalDateTime clock) {
        LocalDate today = clock.toLocalDate();
        Reading[][] days = forecast.days(today, DAYS);
        int now = clock.getHour();
        if (reading.isWet()) return new Rain(reading.isStorm() ? When.STORM_NOW : When.NOW, time(today, dry(days, now + 1)));
        int start = wet(days, now + 1);
        if (start < 0) return new Rain(When.NONE, null);
        int periodEnd = now < DAWN ? DAWN : reading.isNight() ? 24 + DAWN : 24;
        return new Rain(start < periodEnd ? When.SOON : When.LATER, time(today, start));
    }

    private static int wet(Reading[][] days, int from) {
        for (int hour = from; hour < DAYS * 24; hour++) {
            Reading reading = days[hour / 24][hour % 24];
            if (reading != null && reading.isWet()) return hour;
        }
        return -1;
    }

    /** Uma hora seca no meio da chuva não é o fim dela: precisa de duas seguidas. */
    private static int dry(Reading[][] days, int from) {
        for (int hour = from; hour + 1 < DAYS * 24; hour++) {
            Reading first = days[hour / 24][hour % 24];
            Reading second = days[(hour + 1) / 24][(hour + 1) % 24];
            if (first == null || second == null) return -1;
            if (!first.isWet() && !second.isWet()) return hour;
        }
        return -1;
    }

    private static LocalDateTime time(LocalDate today, int hour) {
        return hour < 0 ? null : today.atStartOfDay().plusHours(hour);
    }
}
