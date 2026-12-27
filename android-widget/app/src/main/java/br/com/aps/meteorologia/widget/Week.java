package br.com.aps.meteorologia.widget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Os próximos sete dias, a partir de hoje. */
final class Week {

    enum Sky { SUN, SUN_AND_CLOUDS, CLOUDY, RAIN }

    record Day(DayOfWeek name, int low, int high, Sky sky) {}

    private static final int DAYS = 7;
    /** Com menos que isso, a semana vira só uma linha. */
    private static final int FEWEST = 3;
    /** Um dia cortado pela metade mostraria mínima ou máxima errada. */
    private static final int FULL_DAY = 18;
    private static final int WAKE = 6;

    private Week() {}

    /** Vazia quando a previsão guardada não traz dias suficientes. */
    static List<Day> of(Forecast forecast, LocalDateTime clock) {
        LocalDate today = clock.toLocalDate();
        Reading[][] hours = forecast.days(today, DAYS);
        List<Day> week = new ArrayList<>();
        for (int i = 0; i < DAYS; i++) {
            // hoje, a chuva que já passou não conta
            Day day = day(today.plusDays(i), hours[i], i == 0 ? Math.max(WAKE, clock.getHour()) : WAKE, i == 0);
            if (day == null) break;
            week.add(day);
        }
        return week.size() < FEWEST ? List.of() : week;
    }

    private static Day day(LocalDate date, Reading[] hours, int from, boolean today) {
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        int known = 0;
        for (Reading hour : hours) {
            if (hour == null) continue;
            known++;
            low = Math.min(low, hour.temperature());
            high = Math.max(high, hour.temperature());
        }
        if (known == 0 || (!today && known < FULL_DAY)) return null;
        return new Day(date.getDayOfWeek(), (int) Math.round(low), (int) Math.round(high), sky(hours, from));
    }

    private static Sky sky(Reading[] hours, int from) {
        for (int hour = from; hour < hours.length; hour++) if (hours[hour] != null && hours[hour].isWet()) return Sky.RAIN;
        return switch (Tomorrow.daylight(hours)) {
            case SUNNY -> Sky.SUN;
            case CLOUDY -> Sky.CLOUDY;
            default -> Sky.SUN_AND_CLOUDS;
        };
    }
}
