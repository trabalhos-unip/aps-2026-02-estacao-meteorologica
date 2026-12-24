package br.com.aps.meteorologia.widget;

/** Medidas de uma hora. Campo nulo quer dizer que a API não trouxe aquele valor. */
record Reading(int clock, double temperature, Integer humidity, Integer rainChance, Integer wind, int code) {

    /** Mesma regra do site: noite das 19h às 6h. */
    boolean isNight() {
        return clock < 6 || clock >= 19;
    }
}
