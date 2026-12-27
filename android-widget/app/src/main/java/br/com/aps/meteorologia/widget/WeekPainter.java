package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.Shader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Widget Próximos 7 dias: a faixa vai da mínima à máxima de cada dia e sobe com o calor. */
final class WeekPainter implements Painter {

    private static final float FIRST = 32;
    private static final float LAST = 309.8f;
    private static final float TOP = 32;
    private static final float TALL = 62;
    /** A faixa passa um pouco das bordas do cartão. */
    private static final float BLEED = 8;

    private final Context context;

    WeekPainter(Context context) {
        this.context = context;
    }

    @Override
    public Art paint(Moment moment, float widthDp, float heightDp) {
        List<Week.Day> week = Week.of(moment.forecast(), moment.forecast().clock(moment.now()));
        if (week.isEmpty()) return null;

        Sky.Palette palette = Sky.of(moment.reading()).palette();
        Colors colors = Colors.of(palette);
        Card card = new Card(context, widthDp, heightDp, true);
        colors.coolBackground(card, palette);

        int low = week.stream().mapToInt(Week.Day::low).min().orElseThrow();
        int high = week.stream().mapToInt(Week.Day::high).max().orElseThrow();
        List<PointF> highs = new ArrayList<>();
        List<PointF> lows = new ArrayList<>();
        for (int i = 0; i < week.size(); i++) {
            highs.add(new PointF(x(i, week.size()), y(week.get(i).high(), low, high)));
            lows.add(new PointF(x(i, week.size()), y(week.get(i).low(), low, high)));
        }
        band(card, highs, lows, colors.dark);

        String[] names = context.getResources().getStringArray(R.array.days_short);
        StringBuilder spoken = new StringBuilder();
        for (int i = 0; i < week.size(); i++) {
            Week.Day day = week.get(i);
            float x = highs.get(i).x;
            String name = i == 0 ? context.getString(R.string.today) : names[day.name().ordinal()];
            card.text(day.high() + "°", x + 2, highs.get(i).y - 7, 13, card.semibold, colors.ink, Paint.Align.CENTER, 44);
            card.text(day.low() + "°", x + 2, lows.get(i).y + 16, 12, card.regular, colors.muted, Paint.Align.CENTER, 44);
            card.text(name, x, 134, 13, i == 0 ? card.semibold : card.regular, colors.ink, Paint.Align.CENTER, 44);
            mark(card, colors, day.sky(), x);
            spoken.append(' ').append(context.getString(R.string.week_day, name, day.low(), day.high(), context.getString(sky(day.sky()))));
        }
        return new Art(card.bitmap, context.getString(R.string.week_talkback, moment.city().name()) + spoken);
    }

    private static void band(Card card, List<PointF> highs, List<PointF> lows, boolean dark) {
        List<PointF> top = extended(card, highs);
        List<PointF> bottom = extended(card, lows);
        Collections.reverse(bottom);
        Path path = Curve.of(top);
        path.lineTo(bottom.get(0).x, bottom.get(0).y);
        Curve.follow(path, bottom).close();
        Paint paint = Card.paint(0xFFFFFFFF);
        int[] shades = {0xFFFFBE2E, dark ? 0xFF86A9DD : 0xFF9DB9D8, dark ? 0xFF4C94EE : 0xFF1C66C9};
        paint.setShader(new LinearGradient(0, TOP, 0, TOP + TALL, shades, new float[] {0, .55f, 1}, Shader.TileMode.CLAMP));
        // o recorte segue os cantos redondos do cartão
        int saved = card.canvas.save();
        card.clip();
        card.canvas.drawPath(path, paint);
        card.canvas.restoreToCount(saved);
    }

    private static List<PointF> extended(Card card, List<PointF> points) {
        List<PointF> extended = new ArrayList<>(points);
        extended.add(0, new PointF(card.bounds.left - BLEED, points.get(0).y));
        extended.add(new PointF(card.bounds.right + BLEED, points.get(points.size() - 1).y));
        return extended;
    }

    private static void mark(Card card, Colors colors, Week.Sky sky, float x) {
        if (sky == Week.Sky.RAIN) {
            card.canvas.save();
            card.canvas.translate(x, 147);
            card.canvas.scale(.95f, .95f);
            Path drop = new Path();
            drop.moveTo(0, -6);
            drop.cubicTo(3, -2, 4.4f, 0, 4.4f, 2.4f);
            drop.arcTo(-4.4f, -2, 4.4f, 6.8f, 0, 180, false);
            drop.cubicTo(-4.4f, 0, -3, -2, 0, -6);
            card.canvas.drawPath(drop, Card.paint(colors.dark ? 0xFF8CC0FF : 0xFF1C66C9));
            card.canvas.restore();
            return;
        }
        Paint paint = Card.paint(sky == Week.Sky.CLOUDY ? colors.muted : Colors.YELLOW);
        if (sky != Week.Sky.SUN) paint.setAlpha(128);
        card.canvas.drawCircle(x, 147, 4.2f, paint);
    }

    private static float x(int index, int days) {
        return FIRST + index * (LAST - FIRST) / (days - 1);
    }

    private static float y(int temperature, int low, int high) {
        return TOP + (high - temperature) * TALL / Math.max(high - low, 1);
    }

    private static int sky(Week.Sky sky) {
        return switch (sky) {
            case SUN -> R.string.week_sun;
            case SUN_AND_CLOUDS -> R.string.week_sun_and_clouds;
            case CLOUDY -> R.string.week_cloudy;
            case RAIN -> R.string.week_rain;
        };
    }
}
