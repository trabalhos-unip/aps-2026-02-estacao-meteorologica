package br.com.aps.meteorologia.widget;

/** Condição do tempo em palavras e a paleta que combina com ela. */
record Sky(String label, String shortLabel, Palette palette) {

    enum Palette { SUN, OVERCAST, RAIN, NIGHT_CLEAR, NIGHT }

    /** Os códigos são os da OMM. Os cortes de 50% e 25% de chance de chuva são os do site. */
    static Sky of(Reading reading) {
        int code = reading.code();
        int chance = reading.rainChance() == null ? 0 : reading.rainChance();
        boolean night = reading.isNight();
        Palette wet = night ? Palette.NIGHT : Palette.RAIN;
        Palette cloudy = night ? Palette.NIGHT : Palette.OVERCAST;
        Palette clear = night ? Palette.NIGHT_CLEAR : Palette.SUN;

        if (code >= 95) return new Sky("Trovoada", "Trovoada", wet);
        if (code >= 80 && code <= 82) return new Sky("Pancadas de chuva", "Pancadas", wet);
        if (code >= 61 && code <= 67) return new Sky("Chuva", "Chuva", wet);
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return new Sky("Neve", "Neve", cloudy);
        if (chance >= 50) return new Sky("Pode chover", "Pode chover", wet);
        if (code >= 51 && code <= 57) return new Sky("Garoa", "Garoa", wet);
        if (chance >= 25) return new Sky("Talvez garoe", "Nuvens", cloudy);
        if (code == 45 || code == 48) return new Sky("Neblina", "Neblina", cloudy);
        if (code == 3) return new Sky("Nublado", "Nublado", cloudy);
        if (code == 2) return new Sky(night ? "Entre nuvens" : "Sol com nuvens", "Nuvens", clear);
        if (code == 0 || code == 1) return night ? new Sky("Céu limpo", "Limpo", clear) : new Sky("Sol", "Sol", clear);
        return new Sky("Tempo firme", "Firme", clear);
    }
}
