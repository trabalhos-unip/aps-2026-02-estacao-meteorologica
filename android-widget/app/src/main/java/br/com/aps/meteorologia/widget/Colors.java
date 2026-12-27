package br.com.aps.meteorologia.widget;

/** Paleta dos cartões sem foto, do desenho aprovado. */
final class Colors {

    static final int YELLOW = 0xFFFFC53D;

    static final Colors OVERCAST = light(0xFFF3F6FB, 0xFFCFDCEC);
    private static final Colors SUN = light(0xFFF3F6FB, 0xFFFBE2A0);
    private static final Colors RAIN = dark(0xFF5F7FAE, 0xFF33507F, 0xFFFFFFFF, 0xFFDFE8F6);
    private static final Colors NIGHT = dark(0xFF16264B, 0xFF070D1E, 0xFFF2F6FF, 0xFFB4C2DC);

    final boolean dark;
    final int from;
    final int to;
    final int ink;
    final int muted;
    final int track;
    final int water;
    final int sock;
    final int shadow;

    private Colors(boolean dark, int from, int to, int ink, int muted, int track, int water, int sock, int shadow) {
        this.dark = dark;
        this.from = from;
        this.to = to;
        this.ink = ink;
        this.muted = muted;
        this.track = track;
        this.water = water;
        this.sock = sock;
        this.shadow = shadow;
    }

    private static Colors light(int from, int to) {
        return new Colors(false, from, to, 0xFF10223F, 0xFF485A78, 0xBFFFFFFF, 0xFF3D86E0, 0xFF2F7BDC, 0x6B46587C);
    }

    private static Colors dark(int from, int to, int ink, int muted) {
        return new Colors(true, from, to, ink, muted, 0x29FFFFFF, 0xFF5AA0F5, 0xFF8FC0FF, 0x80000814);
    }

    static Colors of(Sky.Palette palette) {
        return switch (palette) {
            case SUN -> SUN;
            case OVERCAST -> OVERCAST;
            case RAIN -> RAIN;
            case NIGHT, NIGHT_CLEAR -> NIGHT;
        };
    }

    /** De dia, azul claro: o amarelo fica só para o que é quente no desenho. */
    void coolBackground(Card card, Sky.Palette palette) {
        if (dark) background(card, palette);
        else card.gradient(.6f, 1, new int[] {0xFFF6F9FE, 0xFFCFE0F6}, null);
    }

    void background(Card card, Sky.Palette palette) {
        card.gradient(.6f, 1, new int[] {from, to}, null);
        if (palette == Sky.Palette.SUN) {
            card.glow(card.bounds.left + card.bounds.width() * .1f, card.bounds.top, card.bounds.height() * .95f, 0x80FFC53D);
        }
        if (palette == Sky.Palette.NIGHT_CLEAR) card.stars();
    }
}
