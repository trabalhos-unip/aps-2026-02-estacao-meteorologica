package br.com.aps.meteorologia.widget;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** Horário da última atualização, no relógio do celular. */
final class UpdateTime {

    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter EARLIER = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private UpdateTime() {}

    /** Só a hora quando foi hoje; com a data quando não foi. */
    static String label(Instant updatedAt, Instant now, ZoneId zone) {
        if (updatedAt == null) return null;
        ZonedDateTime time = updatedAt.atZone(zone);
        return time.format(time.toLocalDate().equals(now.atZone(zone).toLocalDate()) ? TODAY : EARLIER);
    }
}
