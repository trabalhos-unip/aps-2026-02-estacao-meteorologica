package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.Paint;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Widget Vai chover?: leva ou não o guarda-chuva, na praça da aba Atividades do site. */
final class RainPainter implements Painter {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int HOURS = 0xFFFFD776;
    /** Daqui em diante, o personagem sai de boné e óculos escuros. */
    private static final int HOT = 29;

    private final Context context;

    RainPainter(Context context) {
        this.context = context;
    }

    @Override
    public Art paint(Moment moment, float widthDp, float heightDp) {
        LocalDateTime clock = moment.forecast().clock(moment.now());
        Reading reading = moment.reading();
        Rain rain = Rain.of(moment.forecast(), reading, clock);
        boolean umbrella = rain.when() != Rain.When.LATER && rain.when() != Rain.When.NONE;
        String when = when(rain, reading);
        String[] lines = context.getResources().getStringArray(rain.when() == Rain.When.STORM_NOW ? R.array.rain_wait
                : umbrella ? R.array.rain_take : R.array.rain_leave);
        String time = time(rain, clock.toLocalDate());

        Card card = new Card(context, widthDp, heightDp, true);
        card.photo(scene(reading, umbrella));
        if (!umbrella && reading.isNight() && !reading.isOvercast()) MoonDisc.inScene(card, Moon.at(moment.now()), 196, 22);
        int shade = reading.isNight() ? 0x0A1838 : umbrella ? 0x1C2F52 : 0x0D3A7D;
        card.gradient(1, 0, new int[] {0xFF000000 | shade, 0xEB000000 | shade, shade}, new float[] {0, .4f, .6f});
        card.text(when, 20, 40, 13, card.regular, WHITE, Paint.Align.LEFT, 150);
        card.text(lines[0], 20, 72, 19, card.semibold, WHITE, Paint.Align.LEFT, 150);
        card.text(lines[1], 20, 95, 19, card.semibold, WHITE, Paint.Align.LEFT, 150);
        card.text(time, 20, 138, 14, card.semibold, HOURS, Paint.Align.LEFT, 160);
        return new Art(card.bitmap, context.getString(R.string.rain_talkback, moment.city().name(), when, lines[0], lines[1], time));
    }

    private String when(Rain rain, Reading reading) {
        return switch (rain.when()) {
            case STORM_NOW -> context.getString(R.string.rain_storm);
            // chovendo com chance baixa: o número contradiria a chuva
            case NOW -> reading.chance() >= 50 ? context.getString(R.string.rain_chance, reading.chance()) : context.getString(R.string.rain_now);
            case SOON, LATER, NONE -> context.getString(reading.isNight() ? R.string.this_night : R.string.today);
        };
    }

    private String time(Rain rain, LocalDate today) {
        boolean raining = rain.when() == Rain.When.NOW || rain.when() == Rain.When.STORM_NOW;
        if (rain.time() == null) return context.getString(raining ? R.string.rain_no_end : R.string.rain_none);
        int hour = rain.time().getHour();
        LocalDate date = rain.time().toLocalDate();
        if (rain.when() == Rain.When.SOON) return context.getString(R.string.rain_starts, hour);
        if (raining && date.equals(today)) return context.getString(R.string.rain_stops, hour);
        String day = date.equals(today) ? context.getString(R.string.on_today)
                : date.equals(today.plusDays(1)) ? context.getString(R.string.on_tomorrow)
                : context.getResources().getStringArray(R.array.days_long)[date.getDayOfWeek().ordinal()];
        return context.getString(raining ? R.string.rain_stops_on : R.string.rain_starts_on, day, hour);
    }

    private static int scene(Reading reading, boolean umbrella) {
        if (umbrella) return reading.isNight() ? R.drawable.square_rain_night : R.drawable.square_rain;
        if (reading.isNight()) return R.drawable.square_night;
        if (reading.isOvercast()) return R.drawable.square_cloudy;
        return reading.temperature() >= HOT ? R.drawable.square_hot : R.drawable.square_day;
    }
}
