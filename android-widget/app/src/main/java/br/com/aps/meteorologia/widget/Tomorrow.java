package br.com.aps.meteorologia.widget;

/**
 * Comparação de amanhã com hoje.
 *
 * @param difference graus da máxima de amanhã menos a de hoje, já arredondadas
 * @param sky        o que esperar do céu amanhã
 * @param hour       hora em que a chuva ou a garoa começa; sem uso nos outros casos
 */
record Tomorrow(int difference, Outlook sky, int hour) {

    enum Outlook { RAIN_EARLY, RAIN_FROM, DRIZZLE_FROM, SUNNY, SUN_AND_CLOUDS, CLOUDY }

    private static final int WAKE = 6;
    private static final int[] DAYLIGHT = {8, 17};

    /** Nulo quando a previsão guardada não traz os dois dias. */
    static Tomorrow of(Reading[] today, Reading[] tomorrow) {
        int warmest = warmest(today);
        int next = warmest(tomorrow);
        if (warmest < 0 || next < 0) return null;
        int difference = (int) (Math.round(tomorrow[next].temperature()) - Math.round(today[warmest].temperature()));

        for (int hour = WAKE; hour < 24; hour++) {
            if (tomorrow[hour] != null && tomorrow[hour].isWet()) {
                return new Tomorrow(difference, hour == WAKE ? Outlook.RAIN_EARLY : Outlook.RAIN_FROM, hour);
            }
        }
        for (int hour = WAKE; hour < 24; hour++) {
            if (tomorrow[hour] != null && tomorrow[hour].chance() >= 25) return new Tomorrow(difference, Outlook.DRIZZLE_FROM, hour);
        }
        return new Tomorrow(difference, daylight(tomorrow), 0);
    }

    /** Hora da máxima, ou -1 sem nenhuma hora. */
    static int warmest(Reading[] day) {
        int warmest = -1;
        for (int hour = 0; hour < day.length; hour++) {
            if (day[hour] != null && (warmest < 0 || day[hour].temperature() > day[warmest].temperature())) warmest = hour;
        }
        return warmest;
    }

    /** Céu das horas claras do dia, sem olhar a chuva. */
    static Outlook daylight(Reading[] day) {
        int clear = 0;
        int overcast = 0;
        int known = 0;
        for (int hour = DAYLIGHT[0]; hour <= DAYLIGHT[1]; hour++) {
            if (day[hour] == null) continue;
            known++;
            if (day[hour].isOvercast()) overcast++;
            else if (day[hour].code() <= 1) clear++;
        }
        if (clear * 4 >= known * 3) return Outlook.SUNNY;
        return overcast * 4 >= known * 3 ? Outlook.CLOUDY : Outlook.SUN_AND_CLOUDS;
    }
}
