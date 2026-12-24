package br.com.aps.meteorologia.widget;

/** Biruta: a inclinação mostra a força do vento e a cor segue os avisos de vendaval do INMET. */
final class Windsock {

    static final int YELLOW = 0xFFF5B81F;
    static final int ORANGE = 0xFFF07F1F;
    static final int RED = 0xFFD8322F;

    /** Pares de vento (km/h) e queda (graus). Os pontos 6, 8 e 24 vêm do desenho aprovado. */
    private static final float[][] DROOP = {{0, 74}, {6, 44}, {8, 38}, {24, 8}, {40, 0}};

    private Windsock() {}

    static float droop(int speed) {
        for (int i = 1; i < DROOP.length; i++) {
            float[] from = DROOP[i - 1];
            float[] to = DROOP[i];
            if (speed <= to[0]) return from[1] + (to[1] - from[1]) * (Math.max(speed, 0) - from[0]) / (to[0] - from[0]);
        }
        return 0;
    }

    static int color(int speed, int calm) {
        if (speed > 100) return RED;
        if (speed > 60) return ORANGE;
        return speed >= 40 ? YELLOW : calm;
    }
}
