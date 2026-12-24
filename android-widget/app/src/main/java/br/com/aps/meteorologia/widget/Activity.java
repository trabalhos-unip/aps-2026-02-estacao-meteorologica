package br.com.aps.meteorologia.widget;

/**
 * Atividades e regras da aba Atividades do site (activities/rules.js). Os dois lugares precisam
 * mudar juntos; o ActivityTest compara os resultados com os do site.
 */
enum Activity {
    RUN(5, 22, limits(27, 32), limits(30, 20), limits(30, 70), gale(), null),
    BIKE(5, 21, limits(27, 32), limits(30, 20), limits(30, 60), limits(25, 40), null),
    WALK(5, 22, limits(32, 41), limits(30, 12), limits(50, 80), gale(), null),
    DOG(5, 22, limits(27, 32), null, limits(50, 80), gale(), null),
    LAUNDRY(7, 17, null, null, limits(20, 50), limits(25, 40), limits(80, 95));

    /** Janela de horas seguidas; level vai de 0 (boa) a 3 (perigo). */
    record Window(int start, int end, int level, double cost) {}

    private static final int STORM_WIND = 100;

    /** Primeira e última hora em que a atividade costuma acontecer. */
    final int open;
    final int close;
    // cada limite é {a partir daqui pede cuidado, a partir daqui é melhor evitar}
    private final double[] feels;
    private final double[] dryAir;
    private final double[] rain;
    private final double[] wind;
    private final double[] dampAir;

    Activity(int open, int close, double[] feels, double[] dryAir, double[] rain, double[] wind, double[] dampAir) {
        this.open = open;
        this.close = close;
        this.feels = feels;
        this.dryAir = dryAir;
        this.rain = rain;
        this.wind = wind;
        this.dampAir = dampAir;
    }

    /** Vento que pede cuidado em qualquer atividade: faixas dos avisos de vendaval do INMET. */
    private static double[] gale() {
        return limits(40, 61);
    }

    private static double[] limits(double care, double avoid) {
        return new double[] {care, avoid};
    }

    /** Nota de 0 (boa) a 3 (perigo). O pior fator decide. */
    double score(Reading reading) {
        if (reading.isStorm() || (reading.wind() != null && reading.wind() > STORM_WIND)) return 3;
        Double humidity = asDouble(reading.humidity());
        double worst = Math.max(0, grade(feels, heatIndex(reading.temperature(), humidity), 14));
        worst = Math.max(worst, grade(dryAir, humidity, 100));
        worst = Math.max(worst, grade(rain, asDouble(reading.rainChance()), 0));
        worst = Math.max(worst, grade(wind, asDouble(reading.wind()), 0));
        worst = Math.max(worst, grade(dampAir, humidity, 30));
        // já está chovendo nessa hora, mesmo com a chance baixa: nunca é boa hora
        return reading.isWet() ? Math.max(worst, 1) : worst;
    }

    int level(Reading reading) {
        double score = score(reading);
        return score >= 3 ? 3 : (int) Math.min(2, Math.floor(score));
    }

    /** Melhor janela do dia, de 2 a 4 horas seguidas, ou nulo quando não há mais horário. */
    Window bestWindow(Reading[] day, int from) {
        int first = Math.max(open, from);
        int start = -1;
        double lowest = 0;
        for (int hour = first; hour + 1 <= close; hour++) {
            if (day[hour] == null || day[hour + 1] == null) continue;
            double cost = score(day[hour]) + score(day[hour + 1]) + (level(day[hour]) + level(day[hour + 1])) * 4;
            if (start < 0 || cost < lowest - .02) {
                lowest = cost;
                start = hour;
            }
        }
        if (start < 0) return null;
        int end = start + 2;
        int level = Math.max(level(day[start]), level(day[start + 1]));
        while (end - start < 4 && end <= close && fits(day, end, start, level)) end++;
        while (end - start < 4 && start > first && fits(day, start - 1, end - 1, level)) start--;
        return new Window(start, end, level, lowest);
    }

    private boolean fits(Reading[] day, int hour, int near, int level) {
        return day[hour] != null && level(day[hour]) <= level && score(day[hour]) < score(day[near]) + .25;
    }

    /** Nota contínua de um fator: 0 a 1 boa, 1 a 2 com cuidado, 2 a 3 evite. */
    private static double grade(double[] limits, Double value, double ideal) {
        if (limits == null || value == null) return 0;
        int side = limits[0] > limits[1] ? -1 : 1;
        double distance = (value - ideal) * side;
        double first = (limits[0] - ideal) * side;
        double second = (limits[1] - ideal) * side;
        if (distance < first) return Math.max(0, distance / first);
        if (distance < second) return 1 + (distance - first) / (second - first);
        return Math.min(2.95, 2 + (distance - second) / Math.max(6, second - first));
    }

    /** Sensação térmica pelo índice de calor da NOAA; abaixo de 26,7 °C é a própria temperatura. */
    private static double heatIndex(double temperature, Double humidity) {
        if (temperature < 26.7 || humidity == null) return temperature;
        double f = temperature * 1.8 + 32;
        double h = humidity;
        double index = -42.379 + 2.04901523 * f + 10.14333127 * h - .22475541 * f * h - .00683783 * f * f - .05481717 * h * h
                + .00122874 * f * f * h + .00085282 * f * h * h - .00000199 * f * f * h * h;
        return Math.max(temperature - 1, (index - 32) / 1.8);
    }

    private static Double asDouble(Integer value) {
        return value == null ? null : value.doubleValue();
    }
}
