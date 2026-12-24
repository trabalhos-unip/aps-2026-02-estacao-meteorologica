package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Widget Hoje e amanhã: as duas curvas de temperatura; a área entre elas é quanto esfria ou esquenta. */
final class TomorrowPainter implements Painter {

    private static final float LEFT = 14;
    private static final float RIGHT = Card.WIDE - 14;
    private static final float BOTTOM = 130;
    private static final float TALL = 54;

    private final Context context;

    TomorrowPainter(Context context) {
        this.context = context;
    }

    @Override
    public Art paint(Moment moment, float widthDp, float heightDp) {
        LocalDate date = moment.forecast().clock(moment.now()).toLocalDate();
        Reading[] today = moment.forecast().day(date);
        Reading[] next = moment.forecast().day(date.plusDays(1));
        Tomorrow tomorrow = Tomorrow.of(today, next);
        if (tomorrow == null) return null;

        Sky.Palette palette = Sky.of(moment.reading()).palette();
        Colors colors = Colors.of(palette);
        Card card = new Card(context, widthDp, heightDp, true);
        boolean dark = palette != Sky.Palette.SUN && palette != Sky.Palette.OVERCAST;
        // azul claro de dia, para o amarelo ficar só para quando esquenta
        if (dark) colors.background(card, palette);
        else card.gradient(.6f, 1, new int[] {0xFFF6F9FE, 0xFFCFE0F6}, null);

        String title = title(tomorrow.difference());
        String sky = sky(tomorrow);
        card.text(title, 20, 34, 17, card.semibold, colors.ink, Paint.Align.LEFT, 302);
        card.text(sky, 20, 53, 13, card.regular, colors.muted, Paint.Align.LEFT, 302);

        double low = Math.min(lowest(today), lowest(next));
        double high = Math.max(today[Tomorrow.warmest(today)].temperature(), next[Tomorrow.warmest(next)].temperature());
        List<PointF> now = points(today, low, high);
        List<PointF> then = points(next, low, high);
        boolean cooler = today[Tomorrow.warmest(today)].temperature() > next[Tomorrow.warmest(next)].temperature();
        int accent = !cooler ? Colors.YELLOW : dark ? 0xFF7DB4FF : 0xFF3D86E0;
        area(card, now, then, accent, dark ? .38f : .3f);
        Paint dotted = Card.line(colors.ink, 2);
        dotted.setAlpha(191);
        dotted.setPathEffect(new DashPathEffect(new float[] {1, 5}, 0));
        card.canvas.drawPath(smooth(new Path(), now, true), dotted);
        card.canvas.drawPath(smooth(new Path(), then, true), Card.line(accent, 4));

        peak(card, colors, today, low, high, R.string.day_today, 0xFFFFFFFF, colors.ink, cooler);
        peak(card, colors, next, low, high, R.string.day_tomorrow, accent, 0xFFFFFFFF, !cooler);
        for (int hour = 0; hour < 24; hour += 6) {
            card.text(hour + "h", x(hour), 153, 12, card.regular, colors.muted, hour == 0 ? Paint.Align.LEFT : Paint.Align.CENTER, 40);
        }
        return new Art(card.bitmap, context.getString(R.string.tomorrow_talkback, moment.city().name(), title, sky));
    }

    private void peak(Card card, Colors colors, Reading[] day, double low, double high, int name, int fill, int ring, boolean above) {
        int hour = Tomorrow.warmest(day);
        float x = x(hour);
        float y = y(day[hour].temperature(), low, high);
        card.canvas.drawCircle(x, y, 4.5f, Card.paint(fill));
        card.canvas.drawCircle(x, y, 4.5f, Card.line(ring, 2));
        String label = context.getString(name, Math.round(day[hour].temperature()));
        boolean fits = x + 90 < RIGHT;
        if (above) card.text(label, fits ? x + 10 : x - 10, y - 5, 13, card.semibold, colors.ink, fits ? Paint.Align.LEFT : Paint.Align.RIGHT, 100);
        else card.text(label, Math.max(LEFT + 40, Math.min(RIGHT - 40, x)), Math.min(y + 28, 138), 13, card.semibold, colors.ink, Paint.Align.CENTER, 100);
    }

    /** Só entre as horas que os dois dias têm. */
    private static void area(Card card, List<PointF> now, List<PointF> then, int color, float opacity) {
        if (now.size() < 2) return;
        List<PointF> back = new ArrayList<>();
        for (PointF point : then) {
            if (point.x >= now.get(0).x && point.x <= now.get(now.size() - 1).x) back.add(point);
        }
        if (back.size() < 2) return;
        Collections.reverse(back);
        Path path = smooth(new Path(), now, true);
        path.lineTo(back.get(0).x, back.get(0).y);
        smooth(path, back, false).close();
        Paint paint = Card.paint(color);
        paint.setAlpha(Math.round(opacity * 255));
        card.canvas.drawPath(path, paint);
    }

    /** Curva suave que passa por todos os pontos. */
    private static Path smooth(Path path, List<PointF> points, boolean start) {
        if (points.isEmpty()) return path;
        if (start) path.moveTo(points.get(0).x, points.get(0).y);
        for (int i = 0; i + 1 < points.size(); i++) {
            PointF before = points.get(Math.max(i - 1, 0));
            PointF from = points.get(i);
            PointF to = points.get(i + 1);
            PointF after = points.get(Math.min(i + 2, points.size() - 1));
            path.cubicTo(from.x + (to.x - before.x) / 6, from.y + (to.y - before.y) / 6,
                    to.x - (after.x - from.x) / 6, to.y - (after.y - from.y) / 6, to.x, to.y);
        }
        return path;
    }

    private static List<PointF> points(Reading[] day, double low, double high) {
        List<PointF> points = new ArrayList<>();
        for (int hour = 0; hour < day.length; hour++) {
            if (day[hour] != null) points.add(new PointF(x(hour), y(day[hour].temperature(), low, high)));
        }
        return points;
    }

    private static float x(int hour) {
        return LEFT + hour * (RIGHT - LEFT) / 23;
    }

    private static float y(double temperature, double low, double high) {
        return BOTTOM - (float) ((temperature - low) / Math.max(high - low, 1)) * TALL;
    }

    private static double lowest(Reading[] day) {
        double lowest = Double.MAX_VALUE;
        for (Reading reading : day) if (reading != null) lowest = Math.min(lowest, reading.temperature());
        return lowest;
    }

    private String title(int difference) {
        if (difference == 0) return context.getString(R.string.tomorrow_same);
        return context.getString(difference < 0 ? R.string.tomorrow_cooler : R.string.tomorrow_warmer, Math.abs(difference));
    }

    private String sky(Tomorrow tomorrow) {
        return switch (tomorrow.sky()) {
            case RAIN_EARLY -> context.getString(R.string.tomorrow_rain_early);
            case RAIN_FROM -> context.getString(R.string.tomorrow_rain_from, tomorrow.hour());
            case DRIZZLE_FROM -> context.getString(R.string.tomorrow_drizzle_from, tomorrow.hour());
            case SUNNY -> context.getString(R.string.tomorrow_sunny);
            case SUN_AND_CLOUDS -> context.getString(R.string.tomorrow_sun_and_clouds);
            case CLOUDY -> context.getString(R.string.tomorrow_cloudy);
        };
    }
}
