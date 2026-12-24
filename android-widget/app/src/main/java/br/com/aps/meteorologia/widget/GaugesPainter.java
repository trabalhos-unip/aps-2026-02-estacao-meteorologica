package br.com.aps.meteorologia.widget;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Widget Medidas: temperatura, umidade como água, chuva na coluna e vento na biruta. */
final class GaugesPainter implements Painter {

    private final Context context;

    GaugesPainter(Context context) {
        this.context = context;
    }

    @Override
    public Art paint(Moment moment, float widthDp, float heightDp) {
        Reading reading = moment.reading();
        Sky sky = Sky.of(reading);
        Colors colors = Colors.of(sky.palette());
        String updated = moment.updated();
        Card card = new Card(context, widthDp, heightDp, false);
        colors.background(card, sky.palette());
        if (card.wide) {
            float taken = updated == null ? 0
                    : 12 + card.text(context.getString(R.string.widget_updated, updated), 320, 36, 12, card.regular, colors.muted, Paint.Align.RIGHT, 150);
            card.text(moment.city().name(), 22, 36, 13, card.semibold, colors.ink, Paint.Align.LEFT, 298 - taken);
            card.temperature(reading.temperature(), 20, 100, 54, colors.ink, colors.shadow);
            card.text(sky.label(), 22, 134, 14, card.regular, colors.muted, Paint.Align.LEFT, 126);
            gauges(card, colors, reading, new float[] {178, 236, 294}, 70, 24, true);
        } else {
            float end = card.temperature(reading.temperature(), 18, 56, 42, colors.ink, colors.shadow);
            card.text(sky.shortLabel(), 148, 38, 12, card.semibold, colors.muted, Paint.Align.RIGHT, 148 - end - 6);
            if (updated != null) card.text(updated, 148, 55, 11, card.regular, colors.muted, Paint.Align.RIGHT, 148 - end - 6);
            gauges(card, colors, reading, new float[] {36, 82, 128}, 100, 19, false);
        }
        return new Art(card.bitmap, describe(moment.city(), reading, sky, updated));
    }

    private String describe(City city, Reading reading, Sky sky, String updated) {
        String wind = reading.wind() == null ? "–" : reading.wind() + " km/h";
        String text = context.getString(R.string.widget_talkback, city.name(), Math.round(reading.temperature()),
                sky.label(), percent(reading.humidity()), percent(reading.rainChance()), wind);
        return updated == null ? text : text + " " + context.getString(R.string.widget_updated, updated) + ".";
    }

    private static void gauges(Card card, Colors colors, Reading reading, float[] columns, float cy, float r, boolean labels) {
        humidity(card, colors, reading.humidity(), columns[0], cy, r);
        rainChance(card, colors, reading.rainChance(), columns[1], cy, r);
        wind(card, colors, reading.wind(), columns[2], cy, r);
        String[] values = {percent(reading.humidity()), percent(reading.rainChance()), plain(reading.wind())};
        String[] names = {"Umidade", "Chuva", "km/h"};
        for (int i = 0; i < columns.length; i++) {
            card.text(values[i], columns[i], cy + r + 22, labels ? 14 : 13, card.semibold, colors.ink, Paint.Align.CENTER, 56);
            if (labels) card.text(names[i], columns[i], cy + r + 39, 12, card.regular, colors.muted, Paint.Align.CENTER, 56);
        }
    }

    /** Umidade: água no copo redondo. */
    private static void humidity(Card card, Colors colors, Integer value, float x, float cy, float r) {
        card.canvas.drawCircle(x, cy, r, Card.paint(colors.track));
        if (value == null) return;
        float level = cy + r - 2 * r * value / 100f;
        Path water = new Path();
        water.moveTo(x - r, level);
        water.rQuadTo(r / 2, -5, r, 0);
        water.rQuadTo(r / 2, 5, r, 0);
        water.lineTo(x + r, cy + r);
        water.lineTo(x - r, cy + r);
        water.close();
        Path glass = new Path();
        glass.addCircle(x, cy, r, Path.Direction.CW);
        // interseção de formas em vez de recorte: a borda sai suavizada
        if (value >= 100) water.set(glass);
        else water.op(glass, Path.Op.INTERSECT);
        card.canvas.drawPath(water, Card.paint(colors.water));
    }

    /** Chance de chuva: coluna do pluviômetro. */
    private static void rainChance(Card card, Colors colors, Integer value, float x, float cy, float r) {
        RectF tube = new RectF(x - 10, cy - r, x + 10, cy + r);
        card.canvas.drawRoundRect(tube, 10, 10, Card.paint(colors.track));
        if (value == null) return;
        Path water = new Path();
        water.addRect(x - 10, cy + r - Math.max(2 * r * value / 100f, 3), x + 10, cy + r, Path.Direction.CW);
        Path glass = new Path();
        glass.addRoundRect(tube, 10, 10, Path.Direction.CW);
        water.op(glass, Path.Op.INTERSECT);
        card.canvas.drawPath(water, Card.paint(colors.water));
    }

    /** Vento: biruta, mais caída com vento fraco. */
    private static void wind(Card card, Colors colors, Integer value, float column, float cy, float r) {
        float x = column - r * .72f;
        card.canvas.drawLine(x, cy + r, x, cy - r, Card.line(colors.ink, 2.5f));
        if (value == null) return;
        card.canvas.save();
        card.canvas.translate(x, cy - r + 4);
        card.canvas.rotate(Windsock.droop(value));
        card.canvas.scale(r / 24, r / 24);
        card.canvas.drawPath(Card.polygon(0, -7, 40, -3, 40, 5, 0, 9), Card.paint(Windsock.color(value, colors.sock)));
        card.canvas.drawPath(Card.polygon(10, -6, 18, -5.2f, 18, 7.2f, 10, 8), Card.paint(0xFFFFFFFF));
        card.canvas.drawPath(Card.polygon(26, -4.4f, 33, -3.7f, 33, 5.7f, 26, 6.4f), Card.paint(0xFFFFFFFF));
        card.canvas.restore();
    }

    private static String percent(Integer value) {
        return value == null ? "–" : value + "%";
    }

    private static String plain(Integer value) {
        return value == null ? "–" : String.valueOf(value);
    }
}
