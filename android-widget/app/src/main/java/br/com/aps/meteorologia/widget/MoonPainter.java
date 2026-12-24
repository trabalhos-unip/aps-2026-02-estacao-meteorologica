package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Widget Lua: a fase real da noite e se as nuvens deixam ver. */
final class MoonPainter implements Painter {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int SHADE = 0x0A1C42;
    private static final int EVENING = 21;
    private static final float X = 268;
    private static final float Y = 92;
    private static final float RADIUS = 84;

    private final Context context;

    MoonPainter(Context context) {
        this.context = context;
    }

    @Override
    public Art paint(Moment moment, float widthDp, float heightDp) {
        LocalDateTime clock = moment.forecast().clock(moment.now());
        boolean night = moment.reading().isNight();
        LocalDateTime time = night ? clock : clock.toLocalDate().atTime(EVENING, 0);
        Reading sky = night ? moment.reading() : moment.forecast().day(time.toLocalDate())[EVENING];
        if (sky == null) return null;
        Moon moon = Moon.at(time.atZone(ZoneId.of(moment.forecast().zone())).toInstant());
        boolean hidden = sky.isOvercast();
        boolean day = !night && !hidden;

        Card card = new Card(context, widthDp, heightDp, true);
        int photo = hidden ? R.drawable.sky_clouds : night ? R.drawable.sky_night : R.drawable.sky_day;
        card.photo(photo);
        float shine = moon.lit() / 100f;
        card.glow(X, Y, 150, alpha(night && !hidden ? .42f * shine : .16f * shine) | 0xCFE0FF);
        MoonDisc.draw(card, moon, X, Y, RADIUS, day);
        if (hidden) veil(card, photo);
        card.gradient(1, 0, new int[] {alpha(day ? .62f : .72f) | SHADE, SHADE}, new float[] {0, .62f});

        String when = context.getString(night ? R.string.moon_now : R.string.moon_tonight);
        String name = context.getString(name(moon.name()));
        String lit = context.getString(R.string.moon_lit, moon.lit());
        String view = hidden ? context.getString(R.string.moon_hidden)
                : context.getString(sky.code() == 2 ? R.string.moon_some_clouds : R.string.moon_clear, Math.round(sky.temperature()));
        card.text(when, 20, 38, 13, card.regular, WHITE, Paint.Align.LEFT, 160);
        card.text(name, 20, 72, 25, card.semibold, WHITE, Paint.Align.LEFT, 160);
        card.text(lit, 20, 96, 14, card.regular, WHITE, Paint.Align.LEFT, 160);
        card.text(view, 20, 142, 14, card.semibold, WHITE, Paint.Align.LEFT, 180);
        return new Art(card.bitmap, context.getString(R.string.moon_talkback, moment.city().name(), when, name, lit, view));
    }

    /** Nuvens na frente da lua, mais fechadas embaixo. */
    private static void veil(Card card, int photo) {
        int saved = card.canvas.saveLayer(card.bounds, null);
        card.photo(photo);
        Paint mask = new Paint();
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        LinearGradient gradient = new LinearGradient(0, 0, 0, 1, new int[] {0x00FFFFFF, 0xF5FFFFFF}, new float[] {.1f, .62f}, Shader.TileMode.CLAMP);
        gradient.setLocalMatrix(card.boxMatrix());
        mask.setShader(gradient);
        card.canvas.drawRect(card.bounds, mask);
        card.canvas.restoreToCount(saved);
    }

    private static int name(Moon.Name name) {
        return switch (name) {
            case NEW -> R.string.moon_new;
            case WAXING -> R.string.moon_waxing;
            case FULL -> R.string.moon_full;
            case WANING -> R.string.moon_waning;
        };
    }

    private static int alpha(float opacity) {
        return Math.round(opacity * 255) << 24;
    }
}
