package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.Paint;

/** Widget Atividades: a sugestão do momento sobre a cena da aba Atividades do site. */
final class ActivityPainter implements Painter {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int HOURS = 0xFFFFD776;

    private final Context context;

    ActivityPainter(Context context) {
        this.context = context;
    }

    @Override
    public Art paint(Moment moment, float widthDp, float heightDp) {
        Suggestion suggestion = Suggestion.of(moment.forecast(), moment.now());
        String[] lines = context.getResources().getStringArray(lines(suggestion.activity()));
        String when = context.getString(when(suggestion.when()));
        String hours = hours(suggestion);

        Card card = new Card(context, widthDp, heightDp, true);
        card.photo(scene(suggestion));
        if (suggestion.activity() != null && suggestion.scene().isNight() && !suggestion.scene().isOvercast()) moon(card, Moon.at(moment.now()));
        int shade = suggestion.scene().isNight() ? 0x0A1838 : 0x0D3A7D;
        // claro o bastante para ver a cena e escuro o bastante para o texto branco
        card.gradient(1, 0, new int[] {0xFF000000 | shade, 0xF7000000 | shade, 0xE6000000 | shade, shade}, new float[] {0, .1f, .33f, .5f});
        card.text(when, 20, 40, 13, card.regular, WHITE, Paint.Align.LEFT, 150);
        card.text(lines[0], 20, 72, 19, card.semibold, WHITE, Paint.Align.LEFT, 150);
        card.text(lines[1], 20, 95, 19, card.semibold, WHITE, Paint.Align.LEFT, 150);
        card.text(hours, 20, 138, 15, card.semibold, HOURS, Paint.Align.LEFT, 150);
        return new Art(card.bitmap, context.getString(R.string.activity_talkback, moment.city().name(), when, lines[0], lines[1], hours));
    }

    /** A lua com a fase da noite, no céu da cena; acompanha o corte da imagem. */
    private static void moon(Card card, Moon moon) {
        float scale = Math.max(card.bounds.width() / Card.WIDE, card.bounds.height() / Card.HEIGHT);
        float x = card.bounds.centerX() + (172 - Card.WIDE / 2) * scale;
        float y = card.bounds.centerY() + (19 - Card.HEIGHT / 2) * scale;
        MoonDisc.draw(card, moon, x, y, 10 * scale, false);
    }

    private String hours(Suggestion suggestion) {
        return switch (suggestion.when()) {
            case BEST_NOW, GOOD_NOW, CAREFUL_NOW -> context.getString(R.string.hours_until, suggestion.end());
            case AFTER_RAIN, LATER, TOMORROW, TOMORROW_CAREFUL -> context.getString(R.string.hours_between, suggestion.start(), suggestion.end());
            case NONE -> context.getString(R.string.hours_none);
        };
    }

    private static int when(Suggestion.When when) {
        return switch (when) {
            case BEST_NOW -> R.string.when_best_now;
            case GOOD_NOW -> R.string.when_good_now;
            case AFTER_RAIN -> R.string.when_after_rain;
            case LATER -> R.string.when_later;
            case CAREFUL_NOW -> R.string.when_careful_now;
            case TOMORROW -> R.string.when_tomorrow;
            case TOMORROW_CAREFUL -> R.string.when_tomorrow_careful;
            case NONE -> R.string.when_none;
        };
    }

    private static int lines(Activity activity) {
        if (activity == null) return R.array.activity_none;
        return switch (activity) {
            case RUN -> R.array.activity_run;
            case BIKE -> R.array.activity_bike;
            case WALK -> R.array.activity_walk;
            case DOG -> R.array.activity_dog;
            case LAUNDRY -> R.array.activity_laundry;
        };
    }

    private static int scene(Suggestion suggestion) {
        if (suggestion.activity() == null) return R.drawable.sky_clouds;
        boolean night = suggestion.scene().isNight();
        boolean cloudy = suggestion.scene().isOvercast();
        return switch (suggestion.activity()) {
            case RUN -> night ? R.drawable.scene_run_night : cloudy ? R.drawable.scene_run_cloudy : R.drawable.scene_run_day;
            case BIKE -> night ? R.drawable.scene_bike_night : cloudy ? R.drawable.scene_bike_cloudy : R.drawable.scene_bike_day;
            case WALK -> night ? R.drawable.scene_walk_night : cloudy ? R.drawable.scene_walk_cloudy : R.drawable.scene_walk_day;
            case DOG -> night ? R.drawable.scene_dog_night : cloudy ? R.drawable.scene_dog_cloudy : R.drawable.scene_dog_day;
            case LAUNDRY -> cloudy ? R.drawable.scene_laundry_cloudy : R.drawable.scene_laundry_day;
        };
    }
}
