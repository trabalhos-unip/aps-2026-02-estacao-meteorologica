package br.com.aps.meteorologia.widget;

/** Medidas de uma hora. Campo nulo quer dizer que a API não trouxe aquele valor. */
record Reading(int clock, double temperature, Integer humidity, Integer rainChance, Integer wind, int code) {

    /** Mesma regra do site: noite das 19h às 6h. */
    boolean isNight() {
        return clock < 6 || clock >= 19;
    }

    boolean isStorm() {
        return code >= 95;
    }

    /** Hora de chuva, pelos cortes do site: chance de 50% ou mais, ou código de chuva. */
    boolean isWet() {
        return isStorm() || chance() >= 50 || (code >= 61 && code <= 67) || (code >= 80 && code <= 82);
    }

    /** Chance de chuva, com zero quando não veio. */
    int chance() {
        return rainChance == null ? 0 : rainChance;
    }

    /** Céu encoberto a ponto de esconder o sol ou a lua. */
    boolean isOvercast() {
        return isWet() || code >= 3;
    }
}
